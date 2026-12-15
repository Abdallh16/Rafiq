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

    private const val TAG = "RafiqOcr"

    /**
     * The engine is Tesseract 4 through Tesseract4Android, so the model must be an LSTM one.
     * The previous engine was Tesseract 3.05, which cannot load any Arabic model that exists
     * today: the 3.x-compatible Arabic traineddata no longer ships the legacy classifier, and
     * Tesseract 3 asserts when it tries to load it. That is why OCR produced nonsense.
     */
    const val MODEL_URL =
        "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/ara.traineddata"
    const val MODEL_BYTES = 1_432_056L
    private const val MIN_MODEL_BYTES = 1_300_000L
    private const val DIR = "tessdata"
    private const val MODEL = "ara.traineddata"

    @Volatile
    var cancelRequested = false

    fun modelDir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    fun modelFile(context: Context): File = File(modelDir(context), MODEL)

    fun isModelReady(context: Context): Boolean = modelFile(context).let { it.exists() && it.length() > MIN_MODEL_BYTES }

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
            if (temp.length() < MIN_MODEL_BYTES) {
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
        val started = System.currentTimeMillis()
        return try {
            val ok = api.init(modelDir(context).absolutePath, "ara")
            if (!ok) {
                android.util.Log.e(TAG, "init failed: ${modelFile(context).absolutePath} size=${modelFile(context).length()}")
                return ""
            }
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            api.setImage(bitmap)
            onPageProgress(50)
            val text = api.utF8Text ?: ""
            onPageProgress(100)
            android.util.Log.i(
                TAG,
                "page ${bitmap.width}x${bitmap.height} chars=${text.length} ms=${System.currentTimeMillis() - started}"
            )
            text
        } catch (t: Throwable) {
            android.util.Log.e(TAG, "recognise failed", t)
            ""
        } finally {
            try {
                api.recycle()
            } catch (_: Throwable) {
            }
        }
    }

    fun reset() {
        cancelRequested = false
    }

    /**
     * Greyscale plus a 2%/98% contrast stretch. Scans are usually grey and washed out, and the
     * classic Tesseract classifier does better on a full-range image.
     */
    fun preprocess(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val histogram = IntArray(256)
        for (pixel in pixels) {
            val grey = (((pixel shr 16) and 0xFF) * 77 + ((pixel shr 8) and 0xFF) * 151 + (pixel and 0xFF) * 28) shr 8
            histogram[grey]++
        }
        val total = pixels.size
        var accumulator = 0
        var low = 0
        for (value in 0..255) {
            accumulator += histogram[value]
            if (accumulator > total * 0.02) {
                low = value
                break
            }
        }
        accumulator = 0
        var high = 255
        for (value in 255 downTo 0) {
            accumulator += histogram[value]
            if (accumulator > total * 0.02) {
                high = value
                break
            }
        }
        val range = (high - low).coerceAtLeast(1)

        val output = IntArray(pixels.size)
        for (index in pixels.indices) {
            val pixel = pixels[index]
            val grey = (((pixel shr 16) and 0xFF) * 77 + ((pixel shr 8) and 0xFF) * 151 + (pixel and 0xFF) * 28) shr 8
            val stretched = (((grey - low) * 255) / range).coerceIn(0, 255)
            output[index] = (0xFF shl 24) or (stretched shl 16) or (stretched shl 8) or stretched
        }
        return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
    }
}

/** Hands OCR output back to the import screen without stuffing it through an Intent. */
object OcrResult {
    @Volatile
    var text: String = ""
}
