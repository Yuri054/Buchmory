package com.buchmory.app

import android.app.Application
import com.buchmory.app.data.AppSettings
import com.buchmory.app.data.AppUpdater
import com.buchmory.app.data.BackupManager
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.BookmoryImporter
import com.buchmory.app.data.BuchmoryDatabase

class BuchmoryApplication : Application() {
    private val database by lazy { BuchmoryDatabase.get(this) }
    val repository: BookRepository by lazy { BookRepository(this, database) }
    val backupManager: BackupManager by lazy { BackupManager(this, database) }
    val bookmoryImporter: BookmoryImporter by lazy { BookmoryImporter(this, database) }
    val settings: AppSettings by lazy { AppSettings(this) }
    val updater: AppUpdater by lazy { AppUpdater(this) }
}
