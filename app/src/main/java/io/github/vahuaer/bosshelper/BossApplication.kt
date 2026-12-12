package io.github.vahuaer.bosshelper

import android.app.Application
import io.github.vahuaer.bosshelper.data.AppDatabase

class BossApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }

    override fun onCreate() {
        super.onCreate()
        INSTANCE = this
    }

    companion object {
        private var INSTANCE: BossApplication? = null
        fun getInstance(): BossApplication = INSTANCE!!
    }
}
