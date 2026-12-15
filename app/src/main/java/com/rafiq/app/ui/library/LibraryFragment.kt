package com.rafiq.app.ui.library

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.rafiq.app.R
import com.rafiq.app.data.Bg
import com.rafiq.app.data.ItemType
import com.rafiq.app.data.Repo
import com.rafiq.app.databinding.FragmentLibraryBinding
import com.rafiq.app.databinding.ItemRowBinding
import com.rafiq.app.ui.Dialogs

/**
 * Library: subject -> chapter -> topic -> content items. Every add, rename, delete and
 * reorder writes to the database straight away.
 */
class LibraryFragment : Fragment() {

    private var binding: FragmentLibraryBinding? = null
    private var level = 0
    private var subjectId = -1L
    private var chapterId = -1L
    private var topicId = -1L
    private var subjectTitle = ""
    private var chapterTitle = ""
    private var topicTitle = ""
    private val adapter = RowAdapter()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = FragmentLibraryBinding.inflate(inflater, container, false)
        binding = b
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
        b.btnBack.setOnClickListener { goUp() }
        b.btnAdd.setOnClickListener { addHere() }
        b.btnImport.setOnClickListener {
            startActivity(
                android.content.Intent(requireContext(), com.rafiq.app.importer.ImportActivity::class.java)
            )
        }
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (level > 0) {
                        goUp()
                    } else {
                        isEnabled = false
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )
        return b.root
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    private fun goUp() {
        when (level) {
            3 -> level = 2
            2 -> level = 1
            1 -> level = 0
        }
        reload()
    }

    private fun reload() {
        val b = binding ?: return
        when (level) {
            0 -> {
                b.title.text = "مكتبتي"
                b.subtitle.text = "المواد والأبواب والموضوعات"
                b.btnBack.visibility = View.GONE
                b.btnAdd.text = "مادة"
                Bg.async({
                    Repo.subjects().map { s ->
                        val chapters = Repo.chapters(s.id)
                        val topics = chapters.sumOf { Repo.topics(it.id).size }
                        Row(s.id, s.title, "${chapters.size} باب · $topics موضوع")
                    }
                }) { rows ->
                    show(
                        rows,
                        "المادة = الكتاب أو الكورس اللي بتشتغل عليه.\n" +
                            "تحتها هتضيف أبواب، وتحت كل باب موضوعات، وكل موضوع فيه عناصره.\n" +
                            "اضغط «مادة» واكتب اسمها."
                    )
                }
            }
            1 -> {
                b.title.text = subjectTitle
                b.subtitle.text = "الأبواب"
                b.btnBack.visibility = View.VISIBLE
                b.btnAdd.text = "باب"
                Bg.async({
                    Repo.chapters(subjectId).map { c ->
                        val topics = Repo.topics(c.id)
                        val studied = topics.count { it.status > 0 }
                        Row(c.id, c.title, "${topics.size} موضوع · $studied تمت مذاكرته")
                    }
                }) { rows ->
                    show(rows, "الأبواب بتقسّم المادة. اضغط «باب» واكتب اسمه، وبعدها هتضيف جواه موضوعات.")
                }
            }
            2 -> {
                b.title.text = chapterTitle
                b.subtitle.text = "الموضوعات"
                b.btnBack.visibility = View.VISIBLE
                b.btnAdd.text = "موضوع"
                Bg.async({
                    Repo.topics(chapterId).map { t ->
                        val items = Repo.items(t.id).size
                        val status = when (t.status) {
                            0 -> "جديد"
                            1 -> "قيد المذاكرة"
                            else -> "مفهوم"
                        }
                        Row(t.id, t.title, "$items عنصر · $status")
                    }
                }) { rows ->
                    show(rows, "الموضوع هو أصغر وحدة بتذاكرها. اضغط «موضوع» واكتب اسمه.")
                }
            }
            else -> {
                b.title.text = topicTitle
                b.subtitle.text = "محتوى الموضوع"
                b.btnBack.visibility = View.VISIBLE
                b.btnAdd.text = "عنصر"
                Bg.async({
                    Repo.items(topicId).map { item ->
                        Row(item.id, ItemType.from(item.type).label, item.content)
                    }
                }) { rows ->
                    show(rows, "العناصر هي تفاصيل الموضوع: تعريف، ركن، شرط، نوع، استثناء، ملاحظة، سؤال. اضغط «عنصر».")
                }
            }
        }
    }

    private fun show(rows: List<Row>, emptyText: String) {
        val b = binding ?: return
        adapter.submit(rows)
        b.empty.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        b.list.visibility = if (rows.isEmpty()) View.GONE else View.VISIBLE
        b.emptyText.text = emptyText
    }

    private fun addHere() {
        when (level) {
            0 -> Dialogs.text(requireContext(), "مادة جديدة", "اسم المادة") { title ->
                Bg.async({ Repo.addSubject(title) }) { reload() }
            }
            1 -> Dialogs.text(requireContext(), "باب جديد", "اسم الباب") { title ->
                Bg.async({ Repo.addChapter(subjectId, title) }) { reload() }
            }
            2 -> Dialogs.text(requireContext(), "موضوع جديد", "اسم الموضوع") { title ->
                Bg.async({ Repo.addTopic(chapterId, title) }) { reload() }
            }
            else -> {
                val types = ItemType.entries.map { it.label }
                Dialogs.choose(requireContext(), "نوع العنصر", types) { index ->
                    val type = ItemType.entries[index]
                    Dialogs.text(
                        requireContext(), type.label, "اكتب ${type.label}",
                        multiline = true
                    ) { content ->
                        Bg.async({ Repo.addItem(topicId, type.key, content) }) { reload() }
                    }
                }
            }
        }
    }

    private fun open(row: Row) {
        android.util.Log.i("RafiqLibrary", "open: level=$level -> row ${row.id} (${row.title})")
        when (level) {
            0 -> {
                subjectId = row.id
                subjectTitle = row.title
                level = 1
            }
            1 -> {
                chapterId = row.id
                chapterTitle = row.title
                level = 2
            }
            2 -> {
                topicId = row.id
                topicTitle = row.title
                level = 3
            }
            else -> editItem(row)
        }
        reload()
    }

    private fun menu(row: Row, anchor: View) {
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(0, 1, 0, "تعديل")
        popup.menu.add(0, 2, 1, "أعلى")
        popup.menu.add(0, 3, 2, "أسفل")
        popup.menu.add(0, 4, 3, "حذف")
        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                1 -> edit(row)
                2 -> move(row, up = true)
                3 -> move(row, up = false)
                4 -> confirmDelete(row)
            }
            true
        }
        popup.show()
    }

    private fun edit(row: Row) {
        when (level) {
            0 -> Dialogs.text(requireContext(), "تعديل المادة", "اسم المادة", row.title) { title ->
                Bg.async({ Repo.renameSubject(row.id, title) }) { reload() }
            }
            1 -> Dialogs.text(requireContext(), "تعديل الباب", "اسم الباب", row.title) { title ->
                Bg.async({ Repo.renameChapter(row.id, title) }) { reload() }
            }
            2 -> Dialogs.text(requireContext(), "تعديل الموضوع", "اسم الموضوع", row.title) { title ->
                Bg.async({ Repo.updateTopic(row.id, title, "") }) { reload() }
            }
            else -> editItem(row)
        }
    }

    private fun editItem(row: Row) {
        val types = ItemType.entries.map { it.label }
        Dialogs.choose(requireContext(), "نوع العنصر", types) { index ->
            val type = ItemType.entries[index]
            Dialogs.text(requireContext(), type.label, "النص", row.subtitle, multiline = true) { content ->
                Bg.async({ Repo.updateItem(row.id, type.key, content) }) { reload() }
            }
        }
    }

    private fun move(row: Row, up: Boolean) {
        Bg.async({
            when (level) {
                0 -> Unit
                1 -> Repo.moveChapter(row.id, up)
                2 -> Repo.moveTopic(row.id, up)
                else -> Repo.moveItem(row.id, up)
            }
        }) { reload() }
    }

    private fun confirmDelete(row: Row) {
        val message = when (level) {
            0 -> "هيتحذف \"${row.title}\" وكل الأبواب والموضوعات والعقد والبطاقات اللي جواه."
            1 -> "هيتحذف \"${row.title}\" وكل الموضوعات اللي جواه."
            2 -> "هيتحذف \"${row.title}\" وكل عناصره وبطاقاته."
            else -> "هيتحذف العنصر ده."
        }
        Dialogs.confirm(requireContext(), "حذف؟", message, "احذف") {
            Bg.async({
                when (level) {
                    0 -> Repo.deleteSubject(row.id)
                    1 -> Repo.deleteChapter(row.id)
                    2 -> Repo.deleteTopic(row.id)
                    else -> Repo.deleteItem(row.id)
                }
            }) { reload() }
        }
    }

    data class Row(val id: Long, val title: String, val subtitle: String)

    private inner class RowAdapter : RecyclerView.Adapter<RowAdapter.Holder>() {
        private val rows = ArrayList<Row>()

        fun submit(newRows: List<Row>) {
            rows.clear()
            rows.addAll(newRows)
            notifyDataSetChanged()
        }

        inner class Holder(val binding: ItemRowBinding) : RecyclerView.ViewHolder(binding.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = rows.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = rows[position]
            holder.binding.title.text = row.title
            holder.binding.subtitle.text = row.subtitle
            holder.binding.badge.visibility = View.GONE

            val click = View.OnClickListener {
                android.util.Log.i("RafiqLibrary", "row tapped level=$level id=${row.id} title=${row.title}")
                open(row)
            }
            holder.binding.root.setOnClickListener(click)
            holder.binding.title.setOnClickListener(click)
            holder.binding.subtitle.setOnClickListener(click)
            holder.binding.more.setOnClickListener { menu(row, it) }
        }
    }
}
