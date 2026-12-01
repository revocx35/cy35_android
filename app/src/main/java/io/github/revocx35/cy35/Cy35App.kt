package io.github.revocx35.cy35

import android.app.Application
import io.github.revocx35.cy35.data.AppGraph

class Cy35App : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}
