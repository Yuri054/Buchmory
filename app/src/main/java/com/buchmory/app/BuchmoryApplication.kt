package com.buchmory.app

import android.app.Application
import com.buchmory.app.data.BookRepository
import com.buchmory.app.data.BuchmoryDatabase

class BuchmoryApplication : Application() {
    val repository: BookRepository by lazy {
        BookRepository(this, BuchmoryDatabase.get(this))
    }
}
