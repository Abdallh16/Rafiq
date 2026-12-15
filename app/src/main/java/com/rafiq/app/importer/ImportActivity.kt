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

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        loadFile(uri)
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
            if (trimmed.length < 120) {
                binding.status.text =
                    "الملف ده مفيهوش طبقة نص (غالبًا صور ممسوحة ضوئيًا). مفيش OCR جوه التطبيق، " +
                        "فاستخدم Google Lens أو Drive تحوّل الصفحات لنص، وبعدها اضغط «الصق النص»."
                binding.btnCreate.isEnabled = false
                return@async
            }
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
        binding.status.text = "$headings عنوان و$body سطر نص. اضغط على أي عنوان تعدّله، وزرار النوع بيغيّره."
        adapter.submit(lines)
        binding.btnCreate.isEnabled = headings > 0
        binding.subjectBox.visibility = View.VISIBLE
        if (binding.subjectName.text.isNullOrBlank()) binding.subjectName.setText("مادة جديدة")
    }

    private fun create() {
        val title = binding.subjectName.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            Toast.makeText(this, "اكتب اسم المادة الأول.", Toast.LENGTH_SHORT).show()
            return
        }
        binding.btnCreate.isEnabled = false
        Bg.async({ Importer.create(title, lines) }) {
            Toast.makeText(this, "تم إنشاء المادة. تقدر تعدّل أي حاجة من المكتبة.", Toast.LENGTH_LONG).show()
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
            holder.binding.role.text = if (line.role == 1) "باب" else "موضوع"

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
                    2 -> 1
                    else -> 2
                }
                notifyItemChanged(at)
            }
        }
    }
}
