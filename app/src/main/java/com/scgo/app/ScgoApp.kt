package com.scgo.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.scgo.app.data.ScheduleRepository
import com.scgo.app.data.db.ScgoDatabase
import com.scgo.app.data.diary.DiaryStore
import com.scgo.app.data.secure.PinStore
import com.scgo.app.data.secure.SecureStore
import com.scgo.app.data.settings.SettingsStore

class ScgoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.scgo.app.notify.ScgoRefresh.request(this)
    }
}

/** Простой ручной DI: все зависимости создаются один раз на процесс. */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val secure = SecureStore(context)
    val pin = PinStore(context)
    val db: ScgoDatabase = Room.databaseBuilder(context, ScgoDatabase::class.java, "scgo.db")
        .fallbackToDestructiveMigration()
        .build()
    val diary = DiaryStore(context)
    val repo = ScheduleRepository(context.applicationContext, db, settings, secure, diary)
    val ai = com.scgo.app.ai.AiManager(context)
}
