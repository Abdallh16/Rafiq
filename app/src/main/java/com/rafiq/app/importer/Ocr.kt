package com.rafiq.app.importer

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * On-device OCR. The Arabic model is not shipped in the APK: it is downloaded once, on
 * first use, into the app's own storage. After that the whole thing runs offline.
 */
object Ocr {

    const val MODEL_URL =
        "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/ara.traineddata"
    const val MODEL_BYTES = 1_432_056L
    private const val DIR = "tessdata"
    private const val MODEL = "ara.traineddata"

    @Volatile
    var cancelRequested = false

    fun modelDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun modelFile(context: Context): File = File(modelDir(context), MODEL)

    fun isModelReady(context: Context): Boolean = modelFile(context).let { it.exists() && it.length() > 1_000_000 }

    /** Streams the model to a temp file, then renames it, so a dropped connection cannot leave a broken model. */
    fun download(context: Context, onProgress: (Int, Long) -> Unit): Boolean {
        val dir = modelDir(context)
        val target = File(dir, MODEL)
        val temp = File(dir, "$MODEL.part")
        if (temp.exists()) temp.delete()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            if (connection.responseCode !in 200..299) return false
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: MODEL_BYTES
            connection.inputStream.use { input ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } > 0) {
                        if (cancelRequested) {
                            out.flush()
                            temp.delete()
                            return false
                        }
                        out.write(buffer, 0, read)
                        copied += read
                        onProgress(((copied * 100) / total).toInt().coerceIn(0, 100), copied)
                    }
                }
            }
            if (temp.length() < 1_000_000) {
                temp.delete()
                return false
            }
            if (target.exists()) target.delete()
            return temp.renameTo(target)
        } catch (t: Throwable) {
            temp.delete()
            return false
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Reads one page. Returns an empty string when the page yields nothing, so the caller can
     * say so instead of pretending the page was read.
     */
    fun recognise(context: Context, bitmap: Bitmap, onPageProgress: (Int) -> Unit = {}): String {
        if (cancelRequested) return ""
        val api = TessBaseAPI()
        return try {
            val ok = api.init(modelDir(context).absolutePath, "ara")
            if (!ok) return ""
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            api.setImage(bitmap)
            onPageProgress(50)
            val text = api.utF8Text ?: ""
            onPageProgress(100)
            text
        } catch (t: Throwable) {
            ""
        } finally {
            try {
                api.end()
            } catch (_: Throwable) {
            }
        }
    }

    fun reset() {
        cancelRequested = false
    }
}

/** Hands OCR output back to the import screen without stuffing it through an Intent. */
object OcrResult {
    @Volatile
    var text: String = ""
}
