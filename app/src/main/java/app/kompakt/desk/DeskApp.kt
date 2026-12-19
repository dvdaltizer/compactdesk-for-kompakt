package app.kompakt.desk

import android.app.Application
import android.content.Context
import app.kompakt.desk.desk.DeskData
import app.kompakt.desk.model.Prefs
import app.kompakt.desk.model.Words

class DeskApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Words.app = this
    }

    companion object {
        private lateinit var instance: DeskApp
        val context: Context get() = instance
        val prefs: Prefs by lazy { Prefs(instance) }
        val data: DeskData by lazy { DeskData(instance) }
    }
}
