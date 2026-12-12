package com.example.ghuploader

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GitHubApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun fetchUserRepos(token: String, username: String): List<RepoItem> {
        val arr = callArray(
            token,
            "GET",
            "/user/repos?per_page=100&sort=updated&affiliation=owner,collaborator"
        )
        val result = mutableListOf<RepoItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val fullName = obj.getString("full_name")
            if (username.isEmpty() || fullName.startsWith("$username/", ignoreCase = true)) {
                result.add(
                    RepoItem(
                        name = obj.getString("name"),
                        fullName = fullName,
                        defaultBranch = obj.optString("default_branch", "main"),
                        isPrivate = obj.optBoolean("private", false)
                    )
                )
            }
        }
        if (result.isEmpty() && username.isNotEmpty()) {
            val orgArr = callArray(token, "GET", "/users/$username/repos?per_page=100&sort=updated")
            for (i in 0 until orgArr.length()) {
                val obj = orgArr.getJSONObject(i)
                result.add(
                    RepoItem(
                        name = obj.getString("name"),
                        fullName = obj.getString("full_name"),
                        defaultBranch = obj.optString("default_branch", "main"),
                        isPrivate = obj.optBoolean("private", false)
                    )
                )
            }
        }
        return result
    }

    fun createRepo(token: String, name: String, isPrivate: Boolean): RepoItem {
        val payload = JSONObject()
            .put("name", name)
            .put("private", isPrivate)
            .put("auto_init", true)
        val res = callObject(token, "POST", "/user/repos", payload)
        return RepoItem(
            name = res.getString("name"),
            fullName = res.getString("full_name"),
            defaultBranch = res.optString("default_branch", "main"),
            isPrivate = res.optBoolean("private", isPrivate)
        )
    }

    fun fetchBranches(token: String, repoFullName: String, fallbackBranch: String): List<String> {
        val arr = callArray(token, "GET", "/repos/$repoFullName/branches?per_page=100")
        val branches = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            branches.add(arr.getJSONObject(i).getString("name"))
        }
        if (branches.isEmpty()) {
            branches.add(fallbackBranch.ifEmpty { "main" })
        }
        return branches
    }

    data class TreeSnapshot(
        val headSha: String,
        val treeSha: String,
        val entries: List<TreeNode>,
        val isEmptyRepo: Boolean
    )

    fun fetchRecursiveTree(token: String, repoFullName: String, branch: String): TreeSnapshot {
        val api = "/repos/$repoFullName"
        val refObj = try {
            callObject(token, "GET", "$api/git/ref/heads/$branch", null)
        } catch (e: IOException) {
            if (e.message?.startsWith("409") == true || e.message?.startsWith("404") == true) {
                return TreeSnapshot("", "", emptyList(), isEmptyRepo = true)
            }
            throw e
        }

        val commitSha = refObj.getJSONObject("object").getString("sha")
        val commitObj = callObject(token, "GET", "$api/git/commits/$commitSha", null)
        val treeSha = commitObj.getJSONObject("tree").getString("sha")
        val treeRes = callObject(token, "GET", "$api/git/trees/$treeSha?recursive=1", null)
        val treeArr = treeRes.getJSONArray("tree")

        val nodes = mutableListOf<TreeNode>()
        for (i in 0 until treeArr.length()) {
            val item = treeArr.getJSONObject(i)
            val path = item.getString("path")
            val type = item.getString("type")
            if (type != "blob" && type != "tree") continue
            val name = path.substringAfterLast('/')
            nodes.add(
                TreeNode(
                    path = path,
                    name = name,
                    isDir = (type == "tree"),
                    size = item.optLong("size", 0L),
                    sha = item.getString("sha"),
                    mode = item.optString("mode", if (type == "tree") "040000" else "100644")
                )
            )
        }
        return TreeSnapshot(commitSha, treeSha, nodes, isEmptyRepo = false)
    }

    fun readFileUtf8(token: String, repoFullName: String, blobSha: String): String {
        val blobObj = callObject(token, "GET", "/repos/$repoFullName/git/blobs/$blobSha", null)
        val contentB64 = blobObj.optString("content", "").replace("
", "")
        return String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8)
    }

    fun commitFileContent(
        token: String,
        repoFullName: String,
        branch: String,
        repoPath: String,
        newContent: String,
        commitMessage: String
    ) {
        val bytes = newContent.toByteArray(Charsets.UTF_8)
        commitEntriesWithRetry(
            token = token,
            repoFullName = repoFullName,
            branch = branch,
            commitMessage = commitMessage,
            buildEntries = { _, _ ->
                val blob = callObject(
                    token,
                    "POST",
                    "/repos/$repoFullName/git/blobs",
                    JSONObject()
                        .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
                        .put("encoding", "base64")
                )
                JSONArray().put(
                    JSONObject()
                        .put("path", repoPath)
                        .put("mode", "100644")
                        .put("type", "blob")
                        .put("sha", blob.getString("sha"))
                )
            }
        )
    }

    fun commitEntriesWithRetry(
        token: String,
        repoFullName: String,
        branch: String,
        commitMessage: String,
        onProgress: ((String) -> Unit)? = null,
        buildEntries: (parentSha: String, baseTreeSha: String) -> JSONArray
    ): Int {
        val api = "/repos/$repoFullName"
        val refPath = "$api/git/ref/heads/$branch"
        var lastError: Exception? = null

        for (attempt in 1..3) {
            try {
                val parentSha = try {
                    callObject(token, "GET", refPath, null).getJSONObject("object").getString("sha")
                } catch (e: IOException) {
                    if (e.message?.startsWith("409") != true && e.message?.startsWith("404") != true) throw e
                    onProgress?.invoke("Empty repo initialize hocche...")
                    callObject(
                        token,
                        "PUT",
                        "$api/contents/.gitkeep",
                        JSONObject().put("message", "Initial commit").put("content", "aW5pdAo=")
                    )
                    callObject(token, "GET", refPath, null).getJSONObject("object").getString("sha")
                }

                val baseTreeSha = callObject(token, "GET", "$api/git/commits/$parentSha", null)
                    .getJSONObject("tree").getString("sha")

                val entries = buildEntries(parentSha, baseTreeSha)

                onProgress?.invoke("Commit create hocche...")
                val newTree = callObject(
                    token,
                    "POST",
                    "$api/git/trees",
                    JSONObject().put("base_tree", baseTreeSha).put("tree", entries)
                )
                val newCommit = callObject(
                    token,
                    "POST",
                    "$api/git/commits",
                    JSONObject()
                        .put("message", commitMessage)
                        .put("tree", newTree.getString("sha"))
                        .put("parents", JSONArray().put(parentSha))
                )
                callObject(
                    token,
                    "PATCH",
                    "$api/git/refs/heads/$branch",
                    JSONObject().put("sha", newCommit.getString("sha"))
                )
                return entries.length()
            } catch (e: IOException) {
                lastError = e
                if (e.message?.startsWith("409") == true || e.message?.startsWith("422") == true) {
                    onProgress?.invoke("Ref update retry ($attempt/3)...")
                    Thread.sleep(600L * attempt)
                    continue
                }
                throw e
            }
        }
        throw lastError ?: IOException("Commit failed after retries")
    }

    fun createBlobFromBytes(token: String, repoFullName: String, bytes: ByteArray): String {
        val blob = callObject(
            token,
            "POST",
            "/repos/$repoFullName/git/blobs",
            JSONObject()
                .put("content", Base64.encodeToString(bytes, Base64.NO_WRAP))
                .put("encoding", "base64")
        )
        return blob.getString("sha")
    }

    fun fetchRecursiveTreeArray(token: String, repoFullName: String, treeSha: String): JSONArray {
        return callObject(token, "GET", "/repos/$repoFullName/git/trees/$treeSha?recursive=1", null)
            .getJSONArray("tree")
    }

    private fun callObject(token: String, method: String, path: String, json: JSONObject?): JSONObject {
        val body = json?.toString()?.toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url("https://api.github.com$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .method(method, body)
            .build()
        client.newCall(req).execute().use { r ->
            val s = r.body?.string() ?: ""
            if (!r.isSuccessful) throw IOException("${r.code} ${s.take(200)}")
            return if (s.isEmpty()) JSONObject() else JSONObject(s)
        }
    }

    private fun callArray(token: String, method: String, path: String): JSONArray {
        val req = Request.Builder()
            .url("https://api.github.com$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .method(method, null)
            .build()
        client.newCall(req).execute().use { r ->
            val s = r.body?.string() ?: ""
            if (!r.isSuccessful) throw IOException("${r.code} ${s.take(200)}")
            return if (s.isEmpty()) JSONArray() else JSONArray(s)
        }
    }
}
