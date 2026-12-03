package com.buchmory.app.data

import android.content.Context
import android.graphics.BitmapFactory
import com.google.android.gms.common.moduleinstall.InstallStatusListener
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads the text in a page photo on the device with ML Kit (through Google Play services). */
object TextScanner {
    /** Pick text is switched off for now: it didn't work reliably on phones. */
    const val ENABLED = false

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Thrown when Play services hasn't finished fetching the recognition model. */
    class ModelDownloading(message: String) : IOException(message)

    /** Asks Play services to fetch the model now, in the background, if the phone doesn't have it. */
    fun prepare(context: Context) {
        if (!ENABLED) return
        runCatching {
            val request = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
            ModuleInstall.getClient(context).installModules(request)
        }
    }

    /**
     * Reads [photoPath]. If the model isn't on the phone yet, downloads it first, reporting
     * progress through [onStatus].
     */
    suspend fun read(context: Context, photoPath: String, onStatus: (String) -> Unit = {}): PageText {
        val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(photoPath) }
            ?: throw IOException("Can't open the photo")
        val image = InputImage.fromBitmap(bitmap, 0)
        var result: Text? = null
        for (attempt in 0..3) {
            try {
                result = recognizer.process(image).await()
                break
            } catch (e: MlKitException) {
                if (e.errorCode != MlKitException.UNAVAILABLE || attempt == 3) {
                    if (e.errorCode == MlKitException.UNAVAILABLE) {
                        throw ModelDownloading("The text reader is still downloading. Try again in a minute.")
                    }
                    throw e
                }
                onStatus("Downloading the text reader…")
                if (attempt == 0) installModel(context, onStatus) else delay(3_000)
                onStatus("Reading the page…")
            }
        }
        val text = result ?: throw IOException("No result")
        val lines = text.textBlocks.flatMapIndexed { blockIndex, block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                TextLine(line.text, blockIndex, box.left, box.top, box.right, box.bottom)
            }
        }
        return PageText(bitmap.width, bitmap.height, lines).also { bitmap.recycle() }
    }

    /** Installs the model and waits (up to two minutes) until Play services says it's ready. */
    private suspend fun installModel(context: Context, onStatus: (String) -> Unit) {
        val client = ModuleInstall.getClient(context)
        val finished = CompletableDeferred<Unit>()
        val listener = InstallStatusListener { update ->
            when (update.installState) {
                ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED -> finished.complete(Unit)
                ModuleInstallStatusUpdate.InstallState.STATE_FAILED,
                ModuleInstallStatusUpdate.InstallState.STATE_CANCELED ->
                    finished.completeExceptionally(
                        IOException("Google Play services couldn't download the text reader (error ${update.errorCode})"),
                    )
                else -> update.progressInfo?.let { p ->
                    if (p.totalBytesToDownload > 0) {
                        val percent = (p.bytesDownloaded * 100 / p.totalBytesToDownload).toInt()
                        onStatus("Downloading the text reader… $percent%")
                    }
                }
            }
        }
        val request = ModuleInstallRequest.newBuilder().addApi(recognizer).setListener(listener).build()
        try {
            val response = client.installModules(request).await()
            if (!response.areModulesAlreadyInstalled()) {
                withTimeoutOrNull(120_000) { finished.await() }
                    ?: throw ModelDownloading("The text reader is still downloading. Try again in a minute.")
            }
        } finally {
            runCatching { client.unregisterListener(listener) }
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
