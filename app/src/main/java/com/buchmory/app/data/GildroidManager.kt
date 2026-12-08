package com.buchmory.app.data

import android.content.Context
import android.content.Intent

/**
 * Gildroid Manager installs and updates all the Gildroid apps, Buchmory included. When it's
 * on the phone, Buchmory leaves updates to it instead of asking twice.
 */
object GildroidManager {
    const val PACKAGE = "io.github.yuri054.gildroid"

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun open(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return
        runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
