package com.buchmory.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Build
import java.security.MessageDigest

/**
 * Tells whether the app calling into one of Buchmory's providers is a Gildroid app. Buchmory is
 * signed with its own key, so it can't share a signature permission with them; instead the
 * providers compare the caller's signing certificate with the Gildroid release key.
 */
internal object GildroidCallers {
    /** SHA-256 of the certificate the Gildroid apps (Home, Manager, Scribidib...) are signed with. */
    private val KEYS = setOf(
        "26dbc4dcac6dcecabcb4f47668291bf9043058f9beebeff8f770b162bd5f7c99",
    )

    fun isGildroid(context: Context): Boolean {
        val uid = Binder.getCallingUid()
        if (uid == android.os.Process.myUid()) return true
        val pm = context.packageManager
        return pm.getPackagesForUid(uid).orEmpty().any { pkg -> certificates(pm, pkg).any { it in KEYS } }
    }

    @Suppress("DEPRECATION")
    private fun certificates(pm: PackageManager, pkg: String): List<String> = runCatching {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.let {
                if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory
            }
        } else {
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
        }
        signatures.orEmpty().map { sha256(it.toByteArray()) }
    }.getOrDefault(emptyList())

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
