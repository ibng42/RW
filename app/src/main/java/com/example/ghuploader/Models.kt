package com.example.ghuploader

enum class PanelSide(val label: String) {
    LEFT("LEFT"),
    RIGHT("RIGHT")
}

data class RepoItem(
    val name: String,
    val fullName: String,
    val defaultBranch: String,
    val isPrivate: Boolean
) {
    override fun toString(): String = if (isPrivate) "🔒 $name" else "📁 $name"
}

data class TreeNode(
    val path: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val sha: String,
    val mode: String,
    var isSelected: Boolean = false
)

data class BackgroundJobState(
    val side: PanelSide,
    val summary: String,
    val isRunning: Boolean,
    val isError: Boolean = false,
    val finishedMessage: String? = null
)
