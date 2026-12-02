package com.buchmory.app.data

import org.json.JSONObject

/** A published release that the app can update to. */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val pageUrl: String,
)

object UpdateParser {
    /** Parses GitHub's `releases/latest` response; null if it has no APK. */
    fun parseRelease(json: String): ReleaseInfo? {
        val o = JSONObject(json)
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val name = a.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                return ReleaseInfo(
                    version = o.optString("tag_name").removePrefix("v").removePrefix("V"),
                    notes = o.optString("body"),
                    apkUrl = a.optString("browser_download_url"),
                    apkSize = a.optLong("size"),
                    pageUrl = o.optString("html_url"),
                )
            }
        }
        return null
    }

    /** True if [remote] (e.g. "1.10") is a later version than [current] (e.g. "1.9"). */
    fun isNewer(remote: String, current: String): Boolean {
        val r = numbers(remote)
        val c = numbers(current)
        if (r.isEmpty()) return false
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        // Same numbers: a release is newer than a "-dev" build of it.
        return current.contains('-') && !remote.contains('-')
    }

    private fun numbers(v: String): List<Int> =
        v.substringBefore('-').split('.').mapNotNull { it.trim().toIntOrNull() }
}
