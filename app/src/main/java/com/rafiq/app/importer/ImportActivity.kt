package com.rafiq.app.importer

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rafiq.app.data.Bg
import com.rafiq.app.databinding.ActivityImportBinding
import com.rafiq.app.databinding.ItemImportLineBinding
import com.rafiq.app.ui.BaseActivity
import com.rafiq.app.ui.Dialogs

class ImportActivity : BaseActivity() {

    private lateinit var binding: ActivityImportBinding
    private var lines: List<Importer.Line> = emptyList()
    private val adapter = LineAdapter()

    private var scannedUri: Uri? = null

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        loadFile(uri)
    }

    private val runOcr = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && OcrResult.text.isNotBlank()) {
            analyse(OcrResult.text)
            OcrResult.text = ""
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter

        binding.btnBack.setOnClickListener { finish() }
        binding.btnPick.setOnClickListener {
            pickFile.launch(
                arrayOf(
                    "application/pdf",
                    "text/plain",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "*/*"
                )
            )
        }
        binding.btnPaste.setOnClickListener { pasteText() }
        binding.btnOcr.setOnClickListener {
            val uri = scannedUri ?: return@setOnClickListener
            runOcr.launch(
                android.content.Intent(this, OcrActivity::class.java)
                    .putExtra(OcrActivity.EXTRA_URI, uri.toString())
            )
        }
        binding.btnCreate.setOnClickListener { create() }
        binding.btnCreate.isEnabled = false
        binding.btnPaste.isEnabled = true
    }

    private fun pasteText() {
        Dialogs.text(
            this,
            "الصق النص",
            "لو الكتاب صورة ممسوحة، استخدم أي أداة تحويل لنص على تليفونك (Google Lens أو Drive) وبعدها الصق النص هنا.",
            multiline = true,
            positive = "حلّل النص"
        ) { text ->
            analyse(text)
        }
    }

    private fun loadFile(uri: Uri) {
        val name = Importer.fileName(this, uri)
        binding.status.text = "بقرأ $name …"
        Bg.async({
            val text = Importer.readText(this, uri, name)
            text
        }) { text ->
            val trimmed = text.trim()
            if (trimmed.length < 40) {
                scannedUri = uri
                binding.btnOcr.visibility = View.VISIBLE
                binding.status.text =
                    "الملف ده مفيهوش طبقة نص (غالبًا صور ممسوحة ضوئيًا). اضغط «شغّل OCR» ليقرأ الصفحات " +
                        "على تليفونك، أو «الصق نص» لو عندك النص جاهز."
                binding.btnCreate.isEnabled = false
                return@async
            }
            scannedUri = null
            binding.btnOcr.visibility = View.GONE
            analyse(trimmed)
        }
    }

    private fun analyse(text: String) {
        lines = Importer.analyse(text)
        val headings = lines.count { it.role != 0 }
        val body = lines.size - headings
        if (lines.isEmpty()) {
            binding.status.text = "مفيش نص أطلع منه عناوين."
            binding.btnCreate.isEnabled = false
            return
        }
        binding.status.text = if (headings == 0) {
            "$body سطر نص ومفيش عناوين واضحة. تقدر تنشئ على طول وهيتحط كله تحت «عام ← مقدمة»، وبعدين تقسّمه من المكتبة."
        } else {
            "$headings عنوان و$body سطر نص. اضغط على أي عنوان تعدّله، وزرار النوع بيغيّره."
        }
        adapter.submit(lines)
        binding.btnCreate.isEnabled = true
        binding.subjectBox.visibility = View.VISIBLE
        if (binding.subjectName.text.isNullOrBlank()) binding.subjectName.setText("مادة جديدة")
    }

    private fun create() {
        val title = binding.subjectName.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            Toast.makeText(this, "اكتب اسم المادة الأول.", Toast.LENGTH_SHORT).show()
            return
        }
        if (lines.isEmpty()) {
            Toast.makeText(this, "مفيش نص جاهز للإنشاء.", Toast.LENGTH_SHORT).show()
            return
        }
        binding.btnCreate.isEnabled = false
        binding.status.text = "بننشئ المحتوى…"
        Bg.async({ Importer.create(title, lines) }) { subjectId ->
            binding.status.text = "تم. المادة اتعملت وفيها ${lines.size} سطر."
            Toast.makeText(this, "تم إنشاء المادة. تقدر تعدّل أي حاجة من المكتبة.", Toast.LENGTH_LONG).show()
            setResult(RESULT_OK)
            finish()
        }
    }

    private inner class LineAdapter : RecyclerView.Adapter<LineAdapter.Holder>() {
        private val rows = ArrayList<Importer.Line>()

        fun submit(newLines: List<Importer.Line>) {
            rows.clear()
            rows.addAll(newLines.filter { it.role != 0 })
            notifyDataSetChanged()
        }

        inner class Holder(val binding: ItemImportLineBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemImportLineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val line = rows[position]
            holder.binding.text.text = line.text
            holder.binding.role.text = Importer.roleLabel(line.role)

            holder.binding.text.setOnClickListener {
                val at = holder.bindingAdapterPosition
                if (at == RecyclerView.NO_POSITION) return@setOnClickListener
                Dialogs.text(this@ImportActivity, "تعديل العنوان", "النص", rows[at].text) { edited ->
                    rows[at].text = edited
                    notifyItemChanged(at)
                }
            }

            holder.binding.role.setOnClickListener {
                val at = holder.bindingAdapterPosition
                if (at == RecyclerView.NO_POSITION) return@setOnClickListener
                line.role = when (line.role) {
                    1 -> 2
                    2 -> 3
                    3 -> 4
                    4 -> 1
                    else -> 1
                }
                notifyItemChanged(at)
            }
        }
    }
}
