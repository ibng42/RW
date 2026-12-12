package com.example.ghuploader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object SyncStatusBus {
    private val listeners = ConcurrentHashMap<String, (BackgroundJobState) -> Unit>()
    private val latestStates = ConcurrentHashMap<PanelSide, BackgroundJobState>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun register(key: String, listener: (BackgroundJobState) -> Unit) {
        listeners[key] = listener
        latestStates.values.forEach { state ->
            mainHandler.post { listener(state) }
        }
    }

    fun unregister(key: String) {
        listeners.remove(key)
    }

    fun post(state: BackgroundJobState) {
        latestStates[state.side] = state
        mainHandler.post {
            listeners.values.forEach { it(state) }
        }
    }
}

class GhSyncService : Service() {

    companion object {
        const val CHANNEL_ID = "gh_dual_sync_channel"
        const val NOTIF_ID = 7001

        const val ACTION_UPLOAD_FOLDER = "com.example.ghuploader.ACTION_UPLOAD_FOLDER"
        const val ACTION_UPLOAD_FILES = "com.example.ghuploader.ACTION_UPLOAD_FILES"
        const val ACTION_DELETE_PATHS = "com.example.ghuploader.ACTION_DELETE_PATHS"

        const val EXTRA_SIDE = "extra_side"
        const val EXTRA_TOKEN = "extra_token"
        const val EXTRA_REPO = "extra_repo"
        const val EXTRA_BRANCH = "extra_branch"
        const val EXTRA_PREFIX = "extra_prefix"
        const val EXTRA_MSG = "extra_msg"
        const val EXTRA_MIRROR = "extra_mirror"
        const val EXTRA_FOLDER_URI = "extra_folder_uri"
        const val EXTRA_FILE_URIS = "extra_file_uris"
        const val EXTRA_DELETE_PATHS = "extra_delete_paths"

        fun startUploadFolder(
            context: Context,
            side: PanelSide,
            token: String,
            repoFullName: String,
            branch: String,
            prefix: String,
            commitMsg: String,
            mirror: Boolean,
            folderUri: Uri
        ) {
            val intent = Intent(context, GhSyncService::class.java).apply {
                action = ACTION_UPLOAD_FOLDER
                putExtra(EXTRA_SIDE, side.name)
                putExtra(EXTRA_TOKEN, token)
                putExtra(EXTRA_REPO, repoFullName)
                putExtra(EXTRA_BRANCH, branch)
                putExtra(EXTRA_PREFIX, prefix)
                putExtra(EXTRA_MSG, commitMsg)
                putExtra(EXTRA_MIRROR, mirror)
                putExtra(EXTRA_FOLDER_URI, folderUri.toString())
            }
            startForegroundCompat(context, intent)
        }

        fun startUploadFiles(
            context: Context,
            side: PanelSide,
            token: String,
            repoFullName: String,
            branch: String,
            prefix: String,
            commitMsg: String,
            fileUris: ArrayList<String>
        ) {
            val intent = Intent(context, GhSyncService::class.java).apply {
                action = ACTION_UPLOAD_FILES
                putExtra(EXTRA_SIDE, side.name)
                putExtra(EXTRA_TOKEN, token)
                putExtra(EXTRA_REPO, repoFullName)
                putExtra(EXTRA_BRANCH, branch)
                putExtra(EXTRA_PREFIX, prefix)
                putExtra(EXTRA_MSG, commitMsg)
                putStringArrayListExtra(EXTRA_FILE_URIS, fileUris)
            }
            startForegroundCompat(context, intent)
        }

        fun startDeletePaths(
            context: Context,
            side: PanelSide,
            token: String,
            repoFullName: String,
            branch: String,
            commitMsg: String,
            paths: ArrayList<String>
        ) {
            val intent = Intent(context, GhSyncService::class.java).apply {
                action = ACTION_DELETE_PATHS
                putExtra(EXTRA_SIDE, side.name)
                putExtra(EXTRA_TOKEN, token)
                putExtra(EXTRA_REPO, repoFullName)
                putExtra(EXTRA_BRANCH, branch)
                putExtra(EXTRA_MSG, commitMsg)
                putStringArrayListExtra(EXTRA_DELETE_PATHS, paths)
            }
            startForegroundCompat(context, intent)
        }

        private fun startForegroundCompat(context: Context, intent: Intent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    // Two dedicated worker threads so Left and Right panel repos can sync simultaneously
    private val leftExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val rightExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val api = GitHubApiClient()

    private val activeJobCount = java.util.concurrent.atomic.AtomicInteger(0)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        acquireWakeLock()
        promoteToForeground("GitHub background sync ready")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            if (activeJobCount.get() == 0) stopSelf()
            return START_NOT_STICKY
        }

        val action = intent.action ?: return START_NOT_STICKY
        val sideName = intent.getStringExtra(EXTRA_SIDE) ?: PanelSide.LEFT.name
        val side = runCatching { PanelSide.valueOf(sideName) }.getOrDefault(PanelSide.LEFT)
        val token = intent.getStringExtra(EXTRA_TOKEN) ?: return START_NOT_STICKY
        val repo = intent.getStringExtra(EXTRA_REPO) ?: return START_NOT_STICKY
        val branch = intent.getStringExtra(EXTRA_BRANCH) ?: "main"
        val prefix = intent.getStringExtra(EXTRA_PREFIX) ?: ""
        val msg = intent.getStringExtra(EXTRA_MSG) ?: "Sync via GH Dual Manager"
        val mirror = intent.getBooleanExtra(EXTRA_MIRROR, false)

        promoteToForeground("${side.label} ($repo): Starting...")
        activeJobCount.incrementAndGet()

        val worker = if (side == PanelSide.LEFT) leftExecutor else rightExecutor
        worker.execute {
            try {
                when (action) {
                    ACTION_UPLOAD_FOLDER -> {
                        val uriStr = intent.getStringExtra(EXTRA_FOLDER_URI) ?: throw IOException("Folder URI missing")
                        val folderUri = Uri.parse(uriStr)
                        val rootDoc = DocumentFile.fromTreeUri(applicationContext, folderUri)
                            ?: throw IOException("Folder access denied")
                        val pairs = mutableListOf<Pair<String, Uri>>()
                        collectFiles(rootDoc, prefix, pairs)
                        if (pairs.isEmpty()) throw IOException("Selected folder is empty")
                        runUploadJob(side, token, repo, branch, prefix, msg, mirror, pairs)
                    }
                    ACTION_UPLOAD_FILES -> {
                        val uriList = intent.getStringArrayListExtra(EXTRA_FILE_URIS).orEmpty()
                        if (uriList.isEmpty()) throw IOException("No files selected")
                        val pairs = uriList.mapNotNull { raw ->
                            val u = Uri.parse(raw)
                            val name = resolveDisplayName(u) ?: return@mapNotNull null
                            "$prefix$name" to u
                        }
                        if (pairs.isEmpty()) throw IOException("Could not resolve selected files")
                        runUploadJob(side, token, repo, branch, prefix, msg, false, pairs)
                    }
                    ACTION_DELETE_PATHS -> {
                        val paths = intent.getStringArrayListExtra(EXTRA_DELETE_PATHS).orEmpty()
                        if (paths.isEmpty()) throw IOException("No paths to delete")
                        runDeleteJob(side, token, repo, branch, msg, paths)
                    }
                }
            } catch (e: Exception) {
                val errMsg = "${side.label} [$repo] Error: ${e.message}"
                SyncStatusBus.post(
                    BackgroundJobState(
                        side = side,
                        summary = errMsg,
                        isRunning = false,
                        isError = true,
                        finishedMessage = errMsg
                    )
                )
                updateNotification("Error in ${side.label} ($repo)", e.message ?: "Failed")
            } finally {
                val remaining = activeJobCount.decrementAndGet()
                if (remaining <= 0) {
                    updateNotification("GH Dual Manager", "All background tasks finished")
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            }
        }

        return START_NOT_STICKY
    }

    private fun runUploadJob(
        side: PanelSide,
        token: String,
        repo: String,
        branch: String,
        prefix: String,
        commitMsg: String,
        mirror: Boolean,
        files: List<Pair<String, Uri>>
    ) {
        val total = files.size
        publishRunning(side, repo, "Uploading 0/$total...")

        val uploadedBlobs = LinkedHashMap<String, String>()
        files.forEachIndexed { idx, (repoPath, uri) ->
            val progressText = "Uploading ${idx + 1}/$total: $repoPath"
            publishRunning(side, repo, progressText)
            updateNotification("${side.label} → $repo", "${idx + 1}/$total $repoPath")

            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IOException("Cannot read file: $repoPath")
            val sha = api.createBlobFromBytes(token, repo, bytes)
            uploadedBlobs[repoPath] = sha
        }

        val committedCount = api.commitEntriesWithRetry(
            token = token,
            repoFullName = repo,
            branch = branch,
            commitMessage = commitMsg,
            onProgress = { step -> publishRunning(side, repo, step) }
        ) { _, baseTreeSha ->
            val arr = JSONArray()
            for ((p, blobSha) in uploadedBlobs) {
                arr.put(
                    JSONObject()
                        .put("path", p)
                        .put("mode", "100644")
                        .put("type", "blob")
                        .put("sha", blobSha)
                )
            }
            if (mirror) {
                publishRunning(side, repo, "Mirror check old files...")
                val oldTree = api.fetchRecursiveTreeArray(token, repo, baseTreeSha)
                val keep = uploadedBlobs.keys
                for (i in 0 until oldTree.length()) {
                    val o = oldTree.getJSONObject(i)
                    if (o.optString("type") != "blob") continue
                    val p = o.getString("path")
                    if ((prefix.isEmpty() || p.startsWith(prefix)) && p !in keep) {
                        arr.put(
                            JSONObject()
                                .put("path", p)
                                .put("mode", o.optString("mode", "100644"))
                                .put("type", "blob")
                                .put("sha", JSONObject.NULL)
                        )
                    }
                }
            }
            arr
        }

        val doneMsg = "${side.label} [$repo@$branch]: Done ($committedCount tree ops)"
        SyncStatusBus.post(
            BackgroundJobState(
                side = side,
                summary = doneMsg,
                isRunning = false,
                isError = false,
                finishedMessage = doneMsg
            )
        )
    }

    private fun runDeleteJob(
        side: PanelSide,
        token: String,
        repo: String,
        branch: String,
        commitMsg: String,
        paths: List<String>
    ) {
        publishRunning(side, repo, "Deleting ${paths.size} files...")
        updateNotification("${side.label} → $repo", "Deleting ${paths.size} files...")

        val deletedCount = api.commitEntriesWithRetry(
            token = token,
            repoFullName = repo,
            branch = branch,
            commitMessage = commitMsg,
            onProgress = { step -> publishRunning(side, repo, step) }
        ) { _, _ ->
            val arr = JSONArray()
            for (p in paths) {
                arr.put(
                    JSONObject()
                        .put("path", p)
                        .put("mode", "100644")
                        .put("type", "blob")
                        .put("sha", JSONObject.NULL)
                )
            }
            arr
        }

        val doneMsg = "${side.label} [$repo@$branch]: Deleted $deletedCount files"
        SyncStatusBus.post(
            BackgroundJobState(
                side = side,
                summary = doneMsg,
                isRunning = false,
                isError = false,
                finishedMessage = doneMsg
            )
        )
    }

    private fun publishRunning(side: PanelSide, repo: String, detail: String) {
        SyncStatusBus.post(
            BackgroundJobState(
                side = side,
                summary = "${side.label} [$repo]: $detail",
                isRunning = true,
                isError = false
            )
        )
    }

    private fun collectFiles(dir: DocumentFile, prefix: String, out: MutableList<Pair<String, Uri>>) {
        for (f in dir.listFiles()) {
            val name = f.name ?: continue
            if (f.isDirectory) {
                if (name == ".git") continue
                collectFiles(f, "$prefix$name/", out)
            } else {
                out.add("$prefix$name" to f.uri)
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun promoteToForeground(text: String) {
        val notif = buildNotification("GH Dual Manager", text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotification(title: String, text: String) {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_ID, buildNotification(title, text))
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentIntent(pi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "GitHub Background Sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps multi-repo GitHub uploads and deletes running reliably in background"
            }
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            mgr.createNotificationChannel(ch)
        }
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GHUploader:SyncWakeLock").apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
            }
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        leftExecutor.shutdownNow()
        rightExecutor.shutdownNow()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
