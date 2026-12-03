package com.buchmory.app.data

import android.content.Context
import android.graphics.BitmapFactory
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads the text in a page photo on the device with ML Kit (through Google Play services). */
object TextScanner {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Thrown while Play services is still fetching the recognition model. */
    class ModelDownloading : IOException("Text recognition is still downloading")

    /** Asks Play services to fetch the model in the background, if it hasn't already. */
    fun prepare(context: Context) {
        runCatching { ModuleInstall.getClient(context).deferredInstall(recognizer) }
    }

    suspend fun read(context: Context, photoPath: String): PageText {
        val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(photoPath) }
            ?: throw IOException("Can't open the photo")
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = try {
            recognizer.process(image).await()
        } catch (e: MlKitException) {
            if (e.errorCode != MlKitException.UNAVAILABLE) throw e
            // The model isn't on the phone yet: fetch it now, then try once more.
            val request = ModuleInstallRequest.newBuilder().addApi(recognizer).build()
            runCatching { ModuleInstall.getClient(context).installModules(request).await() }
            try {
                recognizer.process(image).await()
            } catch (again: MlKitException) {
                if (again.errorCode == MlKitException.UNAVAILABLE) throw ModelDownloading()
                throw again
            }
        }
        val lines = result.textBlocks.flatMapIndexed { blockIndex, block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                TextLine(line.text, blockIndex, box.left, box.top, box.right, box.bottom)
            }
        }
        return PageText(bitmap.width, bitmap.height, lines).also { bitmap.recycle() }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
