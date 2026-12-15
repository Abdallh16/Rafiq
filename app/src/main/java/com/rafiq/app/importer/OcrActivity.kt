package com.rafiq.app.importer

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.View
import com.rafiq.app.databinding.ActivityOcrBinding
import com.rafiq.app.data.Bg
import com.rafiq.app.ui.BaseActivity

/**
 * Page-by-page OCR for a scanned PDF. Progress is shown per page, the work runs off the UI
 * thread, and cancel is honoured between pages and during the model download.
 */
class OcrActivity : BaseActivity() {

    private lateinit var binding: ActivityOcrBinding
    private var pageCount = 0
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOcrBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Ocr.reset()
        OcrResult.text = ""

        val uri = intent.getStringExtra(EXTRA_URI)?.let { Uri.parse(it) }
        if (uri == null) {
            finish()
            return
        }

        binding.btnClose.setOnClickListener { cancelAndFinish() }
        binding.btnCancel.setOnClickListener { cancelAndFinish() }
        binding.btnStart.setOnClickListener { start(uri) }

        if (Ocr.isModelReady(this)) {
            binding.modelCard.visibility = View.GONE
            binding.btnStart.isEnabled = true
        } else {
            binding.modelCard.visibility = View.VISIBLE
            binding.btnStart.isEnabled = false
            binding.btnDownload.setOnClickListener { downloadModel(uri) }
        }
        binding.status.text = "المحرك بيقرأ الصفحات واحدة واحدة على تليفونك. النتيجة هتفتح في شاشة المراجعة."
    }

    private fun downloadModel(uri: Uri) {
        binding.btnDownload.isEnabled = false
        binding.downloadProgress.visibility = View.VISIBLE
        binding.status.text = "بنحمّل موديل العربي مرة واحدة…"
        Bg.async({
            Ocr.download(this) { percent, bytes ->
                runOnUiThread {
                    binding.downloadProgress.setProgressCompat(percent, true)
                    binding.status.text = "تحميل الموديل: $percent% (${bytes / 1024} كيلوبايت)"
                }
            }
        }) { ok ->
            binding.downloadProgress.visibility = View.GONE
            binding.btnDownload.isEnabled = true
            if (ok) {
                binding.modelCard.visibility = View.GONE
                binding.btnStart.isEnabled = true
                binding.status.text = "الموديل جاهز. اضغط «ابدأ القراءة»."
            } else {
                binding.status.text =
                    "التحميل ما كملش. اتأكد من الاتصال ومن وجود مساحة فاضية على التليفون، وجرّب تاني."
            }
        }
    }

    private fun start(uri: Uri) {
        if (running) return
        running = true
        binding.btnStart.isEnabled = false
        binding.btnDownload.isEnabled = false
        binding.pageProgress.visibility = View.VISIBLE
        binding.btnCancel.visibility = View.VISIBLE

        Bg.async({
            val out = StringBuilder()
            var descriptor: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                descriptor = contentResolver.openFileDescriptor(uri, "r")
                if (descriptor == null) return@async ""

                renderer = PdfRenderer(descriptor)
                pageCount = renderer.pageCount
                runOnUiThread { binding.pageText.text = "0 / $pageCount" }

                for (index in 0 until pageCount) {
                    if (Ocr.cancelRequested) break
                    val page = renderer.openPage(index)
                    val scale = 2f
                    val bitmap = Bitmap.createBitmap(
                        (page.width * scale).toInt().coerceAtLeast(1),
                        (page.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val text = Ocr.recognise(this, bitmap) { }
                    bitmap.recycle()

                    if (text.isNotBlank()) {
                        out.append(text.trim()).append("\n\n")
                    }
                    val done = index + 1
                    runOnUiThread {
                        binding.pageText.text = "$done / $pageCount"
                        binding.pageProgress.setProgressCompat((done * 100) / pageCount, true)
                        binding.status.text = "بقرأ الصفحة $done من $pageCount…"
                    }
                }
                out.toString()
            } catch (t: Throwable) {
                ""
            } finally {
                try {
                    renderer?.close()
                } catch (_: Throwable) {
                }
                try {
                    descriptor?.close()
                } catch (_: Throwable) {
                }
            }
        }) { text ->
            running = false
            binding.pageProgress.visibility = View.GONE
            binding.btnCancel.visibility = View.GONE
            binding.btnStart.isEnabled = true
            if (Ocr.cancelRequested) {
                binding.status.text = "اتوقف. مفيش حاجة اتخزنت."
                return@async
            }
            if (text.isBlank()) {
                binding.status.text = "الصفحات دي مطلعتش نص مفهوم. جرّب صورة أوضح أو صوّر الصفحة تاني."
                return@async
            }
            OcrResult.text = text
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun cancelAndFinish() {
        Ocr.cancelRequested = true
        if (!running) finish()
    }

    companion object {
        const val EXTRA_URI = "uri"
    }
}
