package com.buchmory.app

import android.app.Application
import com.buchmory.app.data.AppSettings
import com.buchmory.app.data.AppUpdater
import com.buchmory.app.data.BackupManager
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.BookmoryImporter
import com.buchmory.app.data.BuchmoryDatabase
import com.buchmory.app.data.TextScanner

class BuchmoryApplication : Application() {
    private val database by lazy { BuchmoryDatabase.get(this) }
    val repository: BookRepository by lazy { BookRepository(this, database) }
    val backupManager: BackupManager by lazy { BackupManager(this, database) }
    val bookmoryImporter: BookmoryImporter by lazy { BookmoryImporter(this, database) }
    val settings: AppSettings by lazy { AppSettings(this) }
    val updater: AppUpdater by lazy { AppUpdater(this) }

    override fun onCreate() {
        super.onCreate()
        // Ask Play services to fetch the text recognition model in the background, so it's
        // ready the first time someone picks text from a page photo.
        runCatching { TextScanner.prepare(this) }
        // The daily reminder's alarm, in case it was lost (after a force stop, say).
        runCatching { com.buchmory.app.reminder.StreakReminder.sync(this) }
    }
}
