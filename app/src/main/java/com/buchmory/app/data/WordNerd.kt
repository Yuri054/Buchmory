package com.buchmory.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Hands words to the Word Nerd dictionary app, which asks the user to confirm. */
object WordNerd {
    private const val PACKAGE = "io.github.yuri054.wordnerd"
    private const val ACTION_ADD_WORD = "io.github.yuri054.wordnerd.ADD_WORD"

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    enum class SendResult { SENT, NOT_INSTALLED, NEEDS_UPDATE }

    /** Opens Word Nerd's Add word screen filled in with [word]. */
    fun send(context: Context, word: SavedWord, bookTitle: String?, bookAuthor: String?): SendResult {
        val source = when {
            bookTitle.isNullOrBlank() -> ""
            bookAuthor.isNullOrBlank() -> bookTitle
            else -> "$bookTitle by $bookAuthor"
        }
        val intent = Intent(ACTION_ADD_WORD)
            .setPackage(PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra("word", word.word)
            .putExtra("pronunciation", word.pronunciation)
            .putExtra("part_of_speech", word.partOfSpeech)
            .putExtra("definition", word.definition)
            .putExtra("origin", word.origin)
            .putExtra("example", word.example)
            .putExtra("source", source)
        return try {
            context.startActivity(intent)
            SendResult.SENT
        } catch (e: ActivityNotFoundException) {
            if (isInstalled(context)) SendResult.NEEDS_UPDATE else SendResult.NOT_INSTALLED
        }
    }

    fun message(result: SendResult): String? = when (result) {
        SendResult.SENT -> null
        SendResult.NOT_INSTALLED -> "Word Nerd isn't installed"
        SendResult.NEEDS_UPDATE -> "Update Word Nerd to add words from Buchmory"
    }
}
