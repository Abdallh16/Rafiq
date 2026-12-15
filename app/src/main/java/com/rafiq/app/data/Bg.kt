package com.rafiq.app.data

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors

/**
 * Single background thread for every database touch, so writes stay ordered.
 * A failure is reported through [onError] instead of taking the whole app down.
 */
object Bg {
    private const val TAG = "RafiqDb"

    // Two threads: SQLite serialises its own writes, and a single slow task (OCR, a big
    // import) can no longer freeze every read in the app behind it.
    private val exec = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "rafiq-db").apply { priority = Thread.NORM_PRIORITY }
    }
    private val main = Handler(Looper.getMainLooper())

    /** Set once at start-up: shows a readable message instead of crashing. */
    @Volatile
    var onError: ((Throwable) -> Unit)? = null

    fun <T> async(work: () -> T, then: (T) -> Unit) {
        exec.execute {
            val started = System.currentTimeMillis()
            val result = try {
                work()
            } catch (t: Throwable) {
                Log.e(TAG, "background work failed", t)
                main.post { onError?.invoke(t) }
                return@execute
            }
            val elapsed = System.currentTimeMillis() - started
            if (elapsed > 800) Log.w(TAG, "slow background task: ${elapsed}ms")
            main.post {
                try {
                    then(result)
                } catch (t: Throwable) {
                    Log.e(TAG, "result handling failed", t)
                    onError?.invoke(t)
                }
            }
        }
    }

    fun post(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}
