package com.example.ghuploader

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private class PanelController(
        val side: PanelSide,
        val spinnerRepo: Spinner,
        val spinnerBranch: Spinner,
        val btnRefresh: ImageButton,
        val btnUp: ImageButton,
        val tvPath: TextView,
        val cbAll: CheckBox,
        val tvStatus: TextView,
        val swipeRefresh: SwipeRefreshLayout,
        val recyclerView: RecyclerView,
        val btnNewFile: ImageButton,
        val btnUpload: Button,
        val btnDelete: Button
    ) {
        val branches = mutableListOf<String>()
        val allEntries = mutableListOf<TreeNode>()
        val visibleItems = mutableListOf<TreeNode>()
        var currentRepo: RepoItem? = null
        var currentBranch: String = "main"
        var currentPath: String = ""
        lateinit var adapter: PanelFileAdapter
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var toolbar: MaterialToolbar
    private lateinit var tvBgStatus: TextView

    private lateinit var leftPanel: PanelController
    private lateinit var rightPanel: PanelController

    private val api = GitHubApiClient()
    private val uiIoExecutor: ExecutorService = Executors.newCachedThreadPool()
    private val repoList = mutableListOf<RepoItem>()

    private val jobStateBySide = ConcurrentHashMap<PanelSide, BackgroundJobState>()

    // Picker state targeted at whichever panel initiated upload
    private var activePickerSide: PanelSide = PanelSide.LEFT
    private var pickedFilesUris: List<Uri> = emptyList()
    private var pickedFolderUri: Uri? = null
    private var uploadDialogSummaryView: TextView? = null

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional post-notifications permission */ }

    private val pickFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (!uris.isNullOrEmpty()) {
            pickedFilesUris = uris
            pickedFolderUri = null
            uploadDialogSummaryView?.text = "${uris.size} ti file selected"
        }
    }

    private val pickFolderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            pickedFolderUri = uri
            pickedFilesUris = emptyList()
            val folderName = DocumentFile.fromTreeUri(this, uri)?.name ?: uri.lastPathSegment
            uploadDialogSummaryView?.text = "Folder: $folderName"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val masterKey = MasterKey.Builder(this)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        prefs = EncryptedSharedPreferences.create(
            this,
            "ghup_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )

        toolbar = findViewById(R.id.toolbar)
        tvBgStatus = findViewById(R.id.tvBgStatus)
        setSupportActionBar(toolbar)

        requestNotifPermissionIfNeeded()
        initPanels()
        setupBackNavigation()

        val savedUser = prefs.getString("owner", "") ?: ""
        val savedToken = prefs.getString("token", "") ?: ""
        if (savedUser.isEmpty() || savedToken.isEmpty()) {
            showPanelStatus(leftPanel, "Config icon e Username o Token din", true)
            showPanelStatus(rightPanel, "Config icon e Username o Token din", true)
            showConfigDialog()
        } else {
            loadRepositoriesForBothPanels()
        }
    }

    override fun onResume() {
        super.onResume()
        SyncStatusBus.register("MainActivity") { state ->
            jobStateBySide[state.side] = state
            refreshBgBanner()
            if (state.finishedMessage != null && !state.isError) {
                val targetPanel = if (state.side == PanelSide.LEFT) leftPanel else rightPanel
                targetPanel.currentRepo?.let { repo ->
                    loadTreeForPanel(targetPanel, repo, targetPanel.currentBranch)
                }
            }
        }
    }

    override fun onPause() {
        SyncStatusBus.unregister("MainActivity")
        super.onPause()
    }

    private fun refreshBgBanner() {
        val lState = jobStateBySide[PanelSide.LEFT]
        val rState = jobStateBySide[PanelSide.RIGHT]
        val parts = listOfNotNull(lState?.summary, rState?.summary)
        if (parts.isNotEmpty()) {
            tvBgStatus.text = parts.joinToString("  |  ")
            tvBgStatus.setTextColor(
                if (lState?.isError == true || rState?.isError == true) 0xFFFF7B72.toInt()
                else 0xFF58A6FF.toInt()
            )
        }
    }

    private fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun initPanels() {
        leftPanel = PanelController(
            side = PanelSide.LEFT,
            spinnerRepo = findViewById(R.id.spinnerRepoLeft),
            spinnerBranch = findViewById(R.id.spinnerBranchLeft),
            btnRefresh = findViewById(R.id.btnRefreshLeft),
            btnUp = findViewById(R.id.btnUpLeft),
            tvPath = findViewById(R.id.tvPathLeft),
            cbAll = findViewById(R.id.cbAllLeft),
            tvStatus = findViewById(R.id.tvStatusLeft),
            swipeRefresh = findViewById(R.id.swipeLeft),
            recyclerView = findViewById(R.id.rvLeft),
            btnNewFile = findViewById(R.id.btnNewFileLeft),
            btnUpload = findViewById(R.id.btnUploadLeft),
            btnDelete = findViewById(R.id.btnDeleteLeft)
        )

        rightPanel = PanelController(
            side = PanelSide.RIGHT,
            spinnerRepo = findViewById(R.id.spinnerRepoRight),
            spinnerBranch = findViewById(R.id.spinnerBranchRight),
            btnRefresh = findViewById(R.id.btnRefreshRight),
            btnUp = findViewById(R.id.btnUpRight),
            tvPath = findViewById(R.id.tvPathRight),
            cbAll = findViewById(R.id.cbAllRight),
            tvStatus = findViewById(R.id.tvStatusRight),
            swipeRefresh = findViewById(R.id.swipeRight),
            recyclerView = findViewById(R.id.rvRight),
            btnNewFile = findViewById(R.id.btnNewFileRight),
            btnUpload = findViewById(R.id.btnUploadRight),
            btnDelete = findViewById(R.id.btnDeleteRight)
        )

        configureSinglePanel(leftPanel, prefKeyLastRepo = "last_repo_left", defaultIdx = 0)
        configureSinglePanel(rightPanel, prefKeyLastRepo = "last_repo_right", defaultIdx = 1)
    }

    private fun configureSinglePanel(panel: PanelController, prefKeyLastRepo: String, defaultIdx: Int) {
        panel.adapter = PanelFileAdapter(
            items = panel.visibleItems,
            onItemClick = { node ->
                if (hasSelection(panel)) {
                    toggleNodeSelection(panel, node)
                } else if (node.isDir) {
                    panel.currentPath = node.path
                    refreshPanelDirectory(panel)
                } else {
                    showFileActionDialog(panel, node)
                }
            },
            onItemLongClick = { node ->
                toggleNodeSelection(panel, node)
            },
            onCheckChanged = { node, checked ->
                node.isSelected = checked
                updatePanelSelectionBar(panel)
            },
            onEditClick = { node ->
                openCodeEditorForExistingFile(panel, node)
            }
        )

        panel.recyclerView.layoutManager = LinearLayoutManager(this)
        panel.recyclerView.addItemDecoration(DividerItemDecoration(this, DividerItemDecoration.VERTICAL))
        panel.recyclerView.adapter = panel.adapter

        panel.swipeRefresh.setOnRefreshListener {
            val r = panel.currentRepo
            if (r != null) loadTreeForPanel(panel, r, panel.currentBranch)
            else panel.swipeRefresh.isRefreshing = false
        }

        panel.btnRefresh.setOnClickListener {
            val r = panel.currentRepo
            if (r != null) loadTreeForPanel(panel, r, panel.currentBranch)
            else loadRepositoriesForBothPanels()
        }

        panel.btnUp.setOnClickListener {
            navigateUp(panel)
        }

        panel.cbAll.setOnClickListener {
            val checked = panel.cbAll.isChecked
            panel.visibleItems.forEach { it.isSelected = checked }
            panel.adapter.notifyDataSetChanged()
            updatePanelSelectionBar(panel)
        }

        panel.btnDelete.setOnClickListener {
            confirmAndDeleteSelected(panel)
        }

        panel.btnUpload.setOnClickListener {
            if (panel.currentRepo == null) {
                Toast.makeText(this, "${panel.side.label}: Repo select korun", Toast.LENGTH_SHORT).show()
            } else {
                showUploadDialogForPanel(panel)
            }
        }

        panel.btnNewFile.setOnClickListener {
            if (panel.currentRepo == null) {
                Toast.makeText(this, "${panel.side.label}: Repo select korun", Toast.LENGTH_SHORT).show()
            } else {
                showCreateNewFileDialog(panel)
            }
        }

        panel.spinnerRepo.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position in repoList.indices) {
                    val chosen = repoList[position]
                    if (panel.currentRepo?.fullName != chosen.fullName) {
                        panel.currentRepo = chosen
                        panel.currentPath = ""
                        prefs.edit().putString(prefKeyLastRepo, chosen.fullName).apply()
                        loadBranchesForPanel(panel, chosen)
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        panel.spinnerBranch.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position in panel.branches.indices) {
                    val br = panel.branches[position]
                    if (panel.currentBranch != br || panel.allEntries.isEmpty()) {
                        panel.currentBranch = br
                        panel.currentPath = ""
                        panel.currentRepo?.let { loadTreeForPanel(panel, it, br) }
                    }
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun navigateUp(panel: PanelController): Boolean {
        if (hasSelection(panel)) {
            clearPanelSelection(panel)
            return true
        }
        if (panel.currentPath.isNotEmpty()) {
            val slashIdx = panel.currentPath.lastIndexOf('/')
            panel.currentPath = if (slashIdx > 0) panel.currentPath.substring(0, slashIdx) else ""
            refreshPanelDirectory(panel)
            return true
        }
        return false
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (navigateUp(leftPanel) || navigateUp(rightPanel)) return
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_config -> {
                showConfigDialog()
                true
            }
            R.id.action_refresh -> {
                loadRepositoriesForBothPanels()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showConfigDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_config, null)
        val etUser = view.findViewById<TextInputEditText>(R.id.etConfigUsername)
        val etToken = view.findViewById<TextInputEditText>(R.id.etConfigToken)

        etUser.setText(prefs.getString("owner", ""))
        etToken.setText(prefs.getString("token", ""))

        MaterialAlertDialogBuilder(this)
            .setTitle("GitHub Config")
            .setView(view)
            .setPositiveButton("Save & Load Repos") { _, _ ->
                val user = etUser.text?.toString()?.trim() ?: ""
                val token = etToken.text?.toString()?.trim() ?: ""
                if (user.isEmpty() || token.isEmpty()) {
                    Toast.makeText(this, "Username o Token duitai dite hobe", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit()
                        .putString("owner", user)
                        .putString("token", token)
                        .apply()
                    leftPanel.currentRepo = null
                    rightPanel.currentRepo = null
                    loadRepositoriesForBothPanels()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun loadRepositoriesForBothPanels() {
        val token = prefs.getString("token", "") ?: ""
        val owner = prefs.getString("owner", "") ?: ""
        if (token.isEmpty()) return

        leftPanel.swipeRefresh.isRefreshing = true
        rightPanel.swipeRefresh.isRefreshing = true
        showPanelStatus(leftPanel, "Repos load hocche...", true)
        showPanelStatus(rightPanel, "Repos load hocche...", true)

        uiIoExecutor.execute {
            try {
                val repos = api.fetchUserRepos(token, owner)
                runOnUiThread {
                    leftPanel.swipeRefresh.isRefreshing = false
                    rightPanel.swipeRefresh.isRefreshing = false
                    repoList.clear()
                    repoList.addAll(repos)

                    if (repoList.isEmpty()) {
                        showPanelStatus(leftPanel, "Kono repo pawa jayni", true)
                        showPanelStatus(rightPanel, "Kono repo pawa jayni", true)
                        return@runOnUiThread
                    }

                    bindRepoSpinner(leftPanel, "last_repo_left", 0)
                    val rightDefault = if (repoList.size > 1) 1 else 0
                    bindRepoSpinner(rightPanel, "last_repo_right", rightDefault)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    leftPanel.swipeRefresh.isRefreshing = false
                    rightPanel.swipeRefresh.isRefreshing = false
                    showPanelStatus(leftPanel, "Repo error: ${e.message}", true)
                    showPanelStatus(rightPanel, "Repo error: ${e.message}", true)
                }
            }
        }
    }

    private fun bindRepoSpinner(panel: PanelController, prefKey: String, fallbackIdx: Int) {
        val adapter = object : ArrayAdapter<RepoItem>(this, android.R.layout.simple_spinner_item, repoList) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.textSize = 11.5f
                v.setPadding(4, 2, 4, 2)
                return v
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setPadding(24, 20, 24, 20)
                return v
            }
        }
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        panel.spinnerRepo.adapter = adapter

        val savedName = prefs.getString(prefKey, "")
        val idx = repoList.indexOfFirst { it.fullName == savedName }.let {
            if (it >= 0) it else fallbackIdx.coerceIn(0, repoList.lastIndex)
        }
        panel.spinnerRepo.setSelection(idx)
        val chosen = repoList[idx]
        panel.currentRepo = chosen
        panel.currentPath = ""
        loadBranchesForPanel(panel, chosen)
    }

    private fun loadBranchesForPanel(panel: PanelController, repo: RepoItem) {
        val token = prefs.getString("token", "") ?: return
        panel.swipeRefresh.isRefreshing = true
        showPanelStatus(panel, "Branches load hocche...", true)

        uiIoExecutor.execute {
            try {
                val branches = api.fetchBranches(token, repo.fullName, repo.defaultBranch)
                runOnUiThread {
                    panel.branches.clear()
                    panel.branches.addAll(branches)

                    val bAdapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, panel.branches) {
                        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getView(position, convertView, parent) as TextView
                            v.textSize = 11f
                            v.setTextColor(0xFF0969DA.toInt())
                            v.setPadding(2, 2, 2, 2)
                            return v
                        }
                        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                            val v = super.getDropDownView(position, convertView, parent) as TextView
                            v.setPadding(20, 18, 20, 18)
                            return v
                        }
                    }
                    bAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    panel.spinnerBranch.adapter = bAdapter

                    val defIdx = panel.branches.indexOf(repo.defaultBranch).let { if (it >= 0) it else 0 }
                    panel.spinnerBranch.setSelection(defIdx)
                    panel.currentBranch = panel.branches[defIdx]
                    loadTreeForPanel(panel, repo, panel.currentBranch)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    panel.swipeRefresh.isRefreshing = false
                    showPanelStatus(panel, "Branch error: ${e.message}", true)
                }
            }
        }
    }

    private fun loadTreeForPanel(panel: PanelController, repo: RepoItem, branch: String) {
        val token = prefs.getString("token", "") ?: return
        panel.swipeRefresh.isRefreshing = true
        showPanelStatus(panel, "Files load hocche ($branch)...", true)

        uiIoExecutor.execute {
            try {
                val snap = api.fetchRecursiveTree(token, repo.fullName, branch)
                runOnUiThread {
                    panel.swipeRefresh.isRefreshing = false
                    panel.allEntries.clear()
                    panel.allEntries.addAll(snap.entries)
                    refreshPanelDirectory(panel)
                    if (snap.isEmptyRepo) {
                        showPanelStatus(panel, "Repo faka. Upload ba New File din.", true)
                    } else {
                        showPanelStatus(panel, "", false)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    panel.swipeRefresh.isRefreshing = false
                    showPanelStatus(panel, "Tree error: ${e.message}", true)
                }
            }
        }
    }

    private fun refreshPanelDirectory(panel: PanelController) {
        panel.cbAll.isChecked = false
        panel.tvPath.text = if (panel.currentPath.isEmpty()) "/" else "/${panel.currentPath}"

        val prefix = if (panel.currentPath.isEmpty()) "" else "${panel.currentPath}/"
        val items = panel.allEntries.filter { node ->
            if (!node.path.startsWith(prefix)) return@filter false
            val rem = node.path.removePrefix(prefix)
            rem.isNotEmpty() && !rem.contains('/')
        }.map { it.copy(isSelected = false) }
            .sortedWith(compareBy<TreeNode> { !it.isDir }.thenBy { it.name.lowercase() })

        panel.visibleItems.clear()
        panel.visibleItems.addAll(items)
        panel.adapter.notifyDataSetChanged()
        updatePanelSelectionBar(panel)
    }

    private fun toggleNodeSelection(panel: PanelController, node: TreeNode) {
        node.isSelected = !node.isSelected
        panel.adapter.notifyDataSetChanged()
        updatePanelSelectionBar(panel)
    }

    private fun clearPanelSelection(panel: PanelController) {
        panel.visibleItems.forEach { it.isSelected = false }
        panel.cbAll.isChecked = false
        panel.adapter.notifyDataSetChanged()
        updatePanelSelectionBar(panel)
    }

    private fun hasSelection(panel: PanelController): Boolean = panel.visibleItems.any { it.isSelected }

    private fun updatePanelSelectionBar(panel: PanelController) {
        val count = panel.visibleItems.count { it.isSelected }
        if (count > 0) {
            panel.btnDelete.visibility = View.VISIBLE
            panel.btnDelete.text = "Del ($count)"
            panel.cbAll.isChecked = (count == panel.visibleItems.size && panel.visibleItems.isNotEmpty())
        } else {
            panel.btnDelete.visibility = View.GONE
            panel.cbAll.isChecked = false
        }
    }

    private fun confirmAndDeleteSelected(panel: PanelController) {
        val repo = panel.currentRepo ?: return
        val token = prefs.getString("token", "") ?: return
        val selected = panel.visibleItems.filter { it.isSelected }
        if (selected.isEmpty()) return

        val pathsToDelete = ArrayList<String>()
        for (item in selected) {
            if (item.isDir) {
                val dirPrefix = "${item.path}/"
                panel.allEntries.filter { !it.isDir && it.path.startsWith(dirPrefix) }
                    .forEach { pathsToDelete.add(it.path) }
            } else {
                pathsToDelete.add(item.path)
            }
        }

        if (pathsToDelete.isEmpty()) {
            Toast.makeText(this, "Delete korar moto file nei", Toast.LENGTH_SHORT).show()
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("${panel.side.label} Delete (${pathsToDelete.size} files)")
            .setMessage("${repo.fullName} (${panel.currentBranch}) theke ${pathsToDelete.size} ti file delete korben?")
            .setPositiveButton("Delete (Background)") { _, _ ->
                clearPanelSelection(panel)
                GhSyncService.startDeletePaths(
                    context = this,
                    side = panel.side,
                    token = token,
                    repoFullName = repo.fullName,
                    branch = panel.currentBranch,
                    commitMsg = "Delete ${pathsToDelete.size} files via GH Dual Manager",
                    paths = pathsToDelete
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showUploadDialogForPanel(panel: PanelController) {
        val repo = panel.currentRepo ?: return
        val token = prefs.getString("token", "") ?: return

        activePickerSide = panel.side
        pickedFilesUris = emptyList()
        pickedFolderUri = null

        val view = LayoutInflater.from(this).inflate(R.layout.dialog_upload, null)
        val tvTarget = view.findViewById<TextView>(R.id.tvTargetDir)
        val btnPickFiles = view.findViewById<Button>(R.id.btnPickFiles)
        val btnPickFolder = view.findViewById<Button>(R.id.btnPickFolder)
        val tvSummary = view.findViewById<TextView>(R.id.tvPickedSummary)
        val etMsg = view.findViewById<TextInputEditText>(R.id.etUploadCommitMsg)
        val cbMirror = view.findViewById<CheckBox>(R.id.cbUploadMirror)

        uploadDialogSummaryView = tvSummary
        val targetPathDisplay = if (panel.currentPath.isEmpty()) "/" else "/${panel.currentPath}/"
        tvTarget.text = "${panel.side.label} → ${repo.fullName} (${panel.currentBranch}) : $targetPathDisplay"

        btnPickFiles.setOnClickListener {
            activePickerSide = panel.side
            pickFilesLauncher.launch(arrayOf("*/*"))
        }
        btnPickFolder.setOnClickListener {
            activePickerSide = panel.side
            pickFolderLauncher.launch(null)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Upload (${panel.side.label} Panel)")
            .setView(view)
            .setPositiveButton("Start Background Upload") { _, _ ->
                val msg = etMsg.text?.toString()?.trim()?.ifEmpty { "Upload via GH Dual Manager" }
                    ?: "Upload via GH Dual Manager"
                val prefix = if (panel.currentPath.isEmpty()) "" else "${panel.currentPath}/"
                val folderUri = pickedFolderUri
                val fileUris = ArrayList(pickedFilesUris.map { it.toString() })

                if (folderUri != null) {
                    GhSyncService.startUploadFolder(
                        context = this,
                        side = panel.side,
                        token = token,
                        repoFullName = repo.fullName,
                        branch = panel.currentBranch,
                        prefix = prefix,
                        commitMsg = msg,
                        mirror = cbMirror.isChecked,
                        folderUri = folderUri
                    )
                } else if (fileUris.isNotEmpty()) {
                    GhSyncService.startUploadFiles(
                        context = this,
                        side = panel.side,
                        token = token,
                        repoFullName = repo.fullName,
                        branch = panel.currentBranch,
                        prefix = prefix,
                        commitMsg = msg,
                        fileUris = fileUris
                    )
                } else {
                    Toast.makeText(this, "Age file ba folder select korun", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFileActionDialog(panel: PanelController, node: TreeNode) {
        val repo = panel.currentRepo ?: return
        val url = "https://github.com/${repo.fullName}/blob/${panel.currentBranch}/${node.path}"

        MaterialAlertDialogBuilder(this)
            .setTitle(node.name)
            .setMessage("Path: ${node.path}
Size: ${formatBytes(node.size)}")
            .setPositiveButton("Edit Code") { _, _ ->
                openCodeEditorForExistingFile(panel, node)
            }
            .setNeutralButton("Copy URL") { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("GitHub URL", url))
                Toast.makeText(this, "URL copied", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun openCodeEditorForExistingFile(panel: PanelController, node: TreeNode) {
        val repo = panel.currentRepo ?: return
        val token = prefs.getString("token", "") ?: return

        if (node.size > 512_000) {
            Toast.makeText(this, "File > 512 KB, editor e khola jabe na", Toast.LENGTH_SHORT).show()
            return
        }

        val view = LayoutInflater.from(this).inflate(R.layout.dialog_code_editor, null)
        val tvPath = view.findViewById<TextView>(R.id.tvEditorPath)
        val cbWrap = view.findViewById<CheckBox>(R.id.cbWordWrap)
        val etCode = view.findViewById<EditText>(R.id.etCodeContent)
        val etMsg = view.findViewById<TextInputEditText>(R.id.etEditorCommitMsg)

        tvPath.text = "${repo.fullName} : ${node.path}"
        etCode.setText("Loading file content...")
        etMsg.setText("Update ${node.name}")

        cbWrap.setOnCheckedChangeListener { _, isWrapped ->
            etCode.setHorizontallyScrolling(!isWrapped)
        }

        uiIoExecutor.execute {
            try {
                val content = api.readFileUtf8(token, repo.fullName, node.sha)
                runOnUiThread { etCode.setText(content) }
            } catch (e: Exception) {
                runOnUiThread { etCode.setText("// Error loading file: ${e.message}") }
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Edit Code (${panel.side.label})")
            .setView(view)
            .setPositiveButton("Commit & Save") { _, _ ->
                val updated = etCode.text?.toString() ?: ""
                val msg = etMsg.text?.toString()?.trim()?.ifEmpty { "Update ${node.name}" }
                    ?: "Update ${node.name}"
                commitEditedFile(panel, repo, node.path, updated, msg)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCreateNewFileDialog(panel: PanelController) {
        val repo = panel.currentRepo ?: return
        val token = prefs.getString("token", "") ?: return

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 24, 44, 12)
        }
        val etFileName = EditText(this).apply {
            hint = "Filename (e.g. notes.md or Main.kt)"
            setSingleLine(true)
        }
        val etInitialContent = EditText(this).apply {
            hint = "Initial code / text..."
            minLines = 6
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            typeface = android.graphics.Typeface.MONOSPACE
        }
        container.addView(etFileName)
        container.addView(etInitialContent)

        MaterialAlertDialogBuilder(this)
            .setTitle("New File in ${if (panel.currentPath.isEmpty()) "/" else "/${panel.currentPath}"}")
            .setView(container)
            .setPositiveButton("Create & Commit") { _, _ ->
                val fname = etFileName.text.toString().trim().trimStart('/')
                if (fname.isEmpty()) {
                    Toast.makeText(this, "Filename din", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val fullPath = if (panel.currentPath.isEmpty()) fname else "${panel.currentPath}/$fname"
                commitEditedFile(
                    panel = panel,
                    repo = repo,
                    repoPath = fullPath,
                    content = etInitialContent.text.toString(),
                    commitMsg = "Create $fname via GH Dual Manager"
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun commitEditedFile(
        panel: PanelController,
        repo: RepoItem,
        repoPath: String,
        content: String,
        commitMsg: String
    ) {
        val token = prefs.getString("token", "") ?: return
        panel.swipeRefresh.isRefreshing = true
        showPanelStatus(panel, "Saving $repoPath...", true)

        uiIoExecutor.execute {
            try {
                api.commitFileContent(
                    token = token,
                    repoFullName = repo.fullName,
                    branch = panel.currentBranch,
                    repoPath = repoPath,
                    newContent = content,
                    commitMessage = commitMsg
                )
                runOnUiThread {
                    Toast.makeText(this, "Saved: $repoPath", Toast.LENGTH_SHORT).show()
                    loadTreeForPanel(panel, repo, panel.currentBranch)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    panel.swipeRefresh.isRefreshing = false
                    showPanelStatus(panel, "Save error: ${e.message}", true)
                }
            }
        }
    }

    private fun showPanelStatus(panel: PanelController, msg: String, visible: Boolean) {
        panel.tvStatus.text = msg
        panel.tvStatus.visibility = if (visible && msg.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format("%.2f MB", mb)
    }

    private inner class PanelFileAdapter(
        private val items: List<TreeNode>,
        private val onItemClick: (TreeNode) -> Unit,
        private val onItemLongClick: (TreeNode) -> Unit,
        private val onCheckChanged: (TreeNode, Boolean) -> Unit,
        private val onEditClick: (TreeNode) -> Unit
    ) : RecyclerView.Adapter<PanelFileAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val cbSelect: CheckBox = view.findViewById(R.id.cbSelect)
            val ivIcon: ImageView = view.findViewById(R.id.ivIcon)
            val tvName: TextView = view.findViewById(R.id.tvName)
            val tvMeta: TextView = view.findViewById(R.id.tvMeta)
            val btnEdit: ImageButton = view.findViewById(R.id.btnEditFile)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_repo_file, parent, false)
            return VH(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val node = items[position]
            holder.tvName.text = node.name
            holder.ivIcon.setImageResource(if (node.isDir) R.drawable.ic_folder else R.drawable.ic_file)
            holder.tvMeta.text = if (node.isDir) "Dir" else formatBytes(node.size)
            holder.btnEdit.visibility = if (node.isDir) View.GONE else View.VISIBLE

            holder.cbSelect.setOnCheckedChangeListener(null)
            holder.cbSelect.isChecked = node.isSelected
            holder.cbSelect.setOnCheckedChangeListener { _, checked ->
                onCheckChanged(node, checked)
            }

            holder.itemView.setBackgroundColor(if (node.isSelected) 0x1A1F6FEB else 0x00000000)
            holder.itemView.setOnClickListener { onItemClick(node) }
            holder.itemView.setOnLongClickListener {
                onItemLongClick(node)
                true
            }
            holder.btnEdit.setOnClickListener { onEditClick(node) }
        }
    }
}
