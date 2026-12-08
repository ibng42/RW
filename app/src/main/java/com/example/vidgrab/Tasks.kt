package com.example.vidgrab

import java.util.concurrent.CopyOnWriteArrayList

class Task(val id: Int, val url: String, val ref: String, val name: String) {
    @Volatile var progress = "Queued"
    @Volatile var state = 0 // 0 running, 1 done, 2 error, 3 cancelled
    @Volatile var path = ""
    @Volatile var cancelled = false
}

object Tasks {
    val list = CopyOnWriteArrayList<Task>()
    @Volatile var listener: (() -> Unit)? = null
    private var next = 1

    @Synchronized
    fun add(url: String, ref: String, name: String): Task {
        val t = Task(next++, url, ref, name)
        list.add(t)
        return t
    }

    fun changed() { listener?.invoke() }
}
