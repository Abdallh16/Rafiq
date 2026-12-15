package com.rafiq.app.ui.map

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.rafiq.app.R
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Connection
import com.rafiq.app.data.Node
import com.rafiq.app.data.NodeType
import com.rafiq.app.data.Repo
import com.rafiq.app.data.Subject
import com.rafiq.app.databinding.DialogNodeBinding
import com.rafiq.app.databinding.DialogNodeDetailBinding
import com.rafiq.app.databinding.FragmentMapBinding
import com.rafiq.app.ui.Dialogs
import com.rafiq.app.ui.MainActivity

class MapFragment : Fragment() {

    private var binding: FragmentMapBinding? = null
    private var subjects: List<Subject> = emptyList()
    private var current: Subject? = null
    private var nodes: List<Node> = emptyList()
    private var connections: List<Connection> = emptyList()
    private var pendingSource: Node? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = FragmentMapBinding.inflate(inflater, container, false)
        binding = b

        b.mapView.onNodeTap = { node -> showDetails(node) }
        b.mapView.onNodeLongPress = { node, _, _ -> showDetails(node) }
        b.mapView.onNodeMoved = { node ->
            Bg.async({ Repo.saveNodePosition(node.id, node.x, node.y) }) { }
        }
        b.mapView.onEmptyDoubleTap = { x, y -> addNode(x, y) }
        b.mapView.onLinkToggle = { from, to -> toggleLink(from, to) }
        b.btnAddNode.setOnClickListener { addNodeAtCenter() }
        b.btnSearch.setOnClickListener { search() }
        b.btnCancelConnect.setOnClickListener { exitConnectMode() }
        b.btnEmptyAction.setOnClickListener { emptyAction() }

        return b.root
    }

    override fun onResume() {
        super.onResume()
        loadSubjects()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    private fun loadSubjects() {
        Bg.async({ Repo.subjects() }) { list ->
            subjects = list
            val b = binding ?: return@async
            if (list.isEmpty()) {
                b.subjectBox.visibility = View.GONE
                showEmpty("مفيش مواد لسه. ضيف مادة من المكتبة، وبعدها نبني الخريطة.", "افتح المكتبة")
                b.mapView.visibility = View.GONE
                return@async
            }
            b.subjectBox.visibility = View.VISIBLE
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, list.map { it.title })
            b.subjectSpinner.setAdapter(adapter)
            b.subjectSpinner.setOnItemClickListener { _, _, position, _ -> select(list[position]) }

            val remembered = Repo.prefs.lastSubjectId
            val target = list.firstOrNull { it.id == remembered } ?: list.first()
            b.subjectSpinner.setText(target.title, false)
            select(target, fit = current?.id != target.id)
        }
    }

    private fun select(subject: Subject, fit: Boolean = true) {
        current = subject
        Repo.prefs.lastSubjectId = subject.id
        Bg.async({
            Repo.nodes(subject.id) to Repo.connections(subject.id)
        }) { (nodeList, linkList) ->
            nodes = nodeList
            connections = linkList
            val b = binding ?: return@async
            b.mapView.visibility = View.VISIBLE
            b.mapView.setData(nodeList, linkList, fit)
            if (nodeList.isEmpty()) {
                showEmpty("الخريطة بتترسم من المحتوى اللي في المكتبة: كل باب وكل موضوع بيبقى عقدة متوصلة. تقدر كمان تضيف عقدة بإيدك.", "ابنِ الخريطة من المحتوى")
            } else {
                hideEmpty()
            }
        }
    }

    private fun showEmpty(text: String, action: String) {
        val b = binding ?: return
        b.empty.visibility = View.VISIBLE
        b.emptyText.text = text
        b.btnEmptyAction.text = action
        b.hint.visibility = View.GONE
    }

    private fun hideEmpty() {
        val b = binding ?: return
        b.empty.visibility = View.GONE
        b.hint.visibility = View.VISIBLE
    }

    private fun emptyAction() {
        val b = binding ?: return
        val subject = current
        if (subject == null) {
            (activity as? MainActivity)?.selectTab(R.id.nav_library)
            return
        }
        if (b.btnEmptyAction.text == "ابنِ الخريطة من المحتوى") {
            Bg.async({ Repo.buildMapFromLibrary(subject.id) }) { created ->
                if (created == 0) {
                    toast("مفيش أبواب في المادة دي. ضيف أبواب وموضوعات الأول.")
                } else {
                    toast("تم إنشاء $created عقدة من المكتبة.")
                }
                select(subject)
            }
        } else {
            addNodeAtCenter()
        }
    }

    private fun addNodeAtCenter() {
        val mapView = binding?.mapView
        val center = if (mapView != null && mapView.width > 0) {
            mapView.viewportCenterWorld()
        } else {
            0f to 0f
        }
        addNode(center.first, center.second)
    }

    private fun addNode(x: Float, y: Float) {
        val subject = current ?: subjects.firstOrNull()
        if (subject == null) {
            toast("ضيف مادة الأول من المكتبة، وبعدها الخريطة هتشتغل.")
            (activity as? MainActivity)?.selectTab(R.id.nav_library)
            return
        }
        val view = DialogNodeBinding.inflate(layoutInflater)
        val types = NodeType.entries
        view.typeInput.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, types.map { it.label })
        )
        view.typeInput.setText(types[2].label, false)

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("عقدة جديدة")
            .setView(view.root)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("أضف") { _, _ ->
                val title = view.titleInput.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    toast("العقدة محتاجة عنوان.")
                    return@setPositiveButton
                }
                val index = types.indexOfFirst { it.label == view.typeInput.text.toString() }
                val type = if (index >= 0) types[index] else NodeType.TOPIC
                val content = view.contentInput.text?.toString()?.trim().orEmpty()
                Bg.async({
                    val id = Repo.addNode(subject.id, type.key, title, content, x, y)
                    id to Repo.nodeCount(subject.id)
                }) { (newId, count) ->
                    if (newId <= 0L) {
                        toast("العقدة ماتخزنتش. جرّب تاني.")
                        return@async
                    }
                    hideEmpty()
                    // Always frame the whole map after an add: a node created at the viewport
                    // centre of a not-yet-laid-out canvas landed at 0,0 and was never visible.
                    select(subject, fit = true)
                    toast("تمت إضافة «$title». الخريطة فيها $count عقدة.")
                }
            }
            .show()
    }

    private fun showDetails(node: Node) {
        val b = binding ?: return
        val sheet = BottomSheetDialog(requireContext())
        val view = DialogNodeDetailBinding.inflate(layoutInflater)
        view.typeText.text = NodeType.from(node.type).label
        view.titleText.text = node.title
        view.contentText.text = node.content.ifEmpty { "مفيش محتوى مكتوب." }
        view.btnEdit.setOnClickListener {
            sheet.dismiss()
            editNode(node)
        }
        view.btnConnect.setOnClickListener {
            sheet.dismiss()
            startConnectMode(node)
        }
        view.btnLinks.setOnClickListener {
            sheet.dismiss()
            showLinks(node)
        }
        view.btnDelete.setOnClickListener {
            sheet.dismiss()
            deleteNode(node)
        }
        sheet.setContentView(view.root)
        sheet.show()
    }

    private fun editNode(node: Node) {
        val view = DialogNodeBinding.inflate(layoutInflater)
        val types = NodeType.entries
        view.typeInput.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, types.map { it.label })
        )
        view.typeInput.setText(NodeType.from(node.type).label, false)
        view.titleInput.setText(node.title)
        view.contentInput.setText(node.content)

        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("تعديل العقدة")
            .setView(view.root)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ") { _, _ ->
                val title = view.titleInput.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    toast("العقدة محتاجة عنوان.")
                    return@setPositiveButton
                }
                val index = types.indexOfFirst { it.label == view.typeInput.text.toString() }
                val type = if (index >= 0) types[index] else NodeType.from(node.type)
                val content = view.contentInput.text?.toString()?.trim().orEmpty()
                Bg.async({ Repo.updateNode(node.id, type.key, title, content) }) {
                    current?.let { select(it, fit = false) }
                }
            }
            .show()
    }

    private fun deleteNode(node: Node) {
        Bg.async({ Repo.connectionsFor(node.id) }) { links ->
            val message = if (links > 0) {
                "هتتحذف \"${node.title}\" و$links وصلة مرتبطة بيها."
            } else {
                "هتتحذف \"${node.title}\"."
            }
            Dialogs.confirm(requireContext(), "حذف العقدة؟", message, "احذف") {
                Bg.async({ Repo.deleteNode(node.id) }) {
                    current?.let { select(it, fit = false) }
                }
            }
        }
    }

    private fun startConnectMode(node: Node) {
        val b = binding ?: return
        pendingSource = node
        b.connectBanner.visibility = View.VISIBLE
        b.connectText.text = "من «${node.title}» — اضغط على العقدة التانية. لو فيه وصلة موجودة هتتشال."
        b.mapView.connectMode = true
        b.mapView.pendingSource = node
    }

    private fun exitConnectMode() {
        val b = binding ?: return
        pendingSource = null
        b.connectBanner.visibility = View.GONE
        b.mapView.connectMode = false
        b.mapView.pendingSource = null
    }

    private fun toggleLink(from: Node, to: Node) {
        val subject = current ?: return
        Bg.async({ Repo.addConnection(subject.id, from.id, to.id) }) { added ->
            if (!added) {
                Bg.async({ Repo.deleteConnectionBetween(from.id, to.id) }) {
                    toast("تم فصل الوصلة بين «${from.title}» و«${to.title}».")
                    exitConnectMode()
                    select(subject, fit = false)
                }
            } else {
                toast("تم التوصيل.")
                exitConnectMode()
                select(subject, fit = false)
            }
        }
    }

    private fun showLinks(node: Node) {
        Bg.async({
            val links = Repo.connections(current?.id ?: -1L).filter { it.fromNode == node.id || it.toNode == node.id }
            links.map { link ->
                val otherId = if (link.fromNode == node.id) link.toNode else link.fromNode
                val other = nodes.firstOrNull { it.id == otherId }
                link to (other?.title ?: "؟")
            }
        }) { pairs ->
            if (pairs.isEmpty()) {
                toast("مفيش وصلات على العقدة دي.")
                return@async
            }
            Dialogs.choose(requireContext(), "الوصلات — اضغط واحدة لفصلها", pairs.map { it.second }) { index ->
                val link = pairs[index].first
                Dialogs.confirm(requireContext(), "فصل الوصلة؟", "هتتشال الوصلة بين العقدتين.", "افصل") {
                    Bg.async({ Repo.deleteConnection(link.id) }) {
                        current?.let { select(it, fit = false) }
                    }
                }
            }
        }
    }

    private fun search() {
        val subject = current ?: return
        Dialogs.text(requireContext(), "بحث في الخريطة", "اكتب كلمة") { text ->
            Bg.async({ Repo.searchNodes(subject.id, text) }) { found ->
                if (found.isEmpty()) {
                    toast("مفيش عقدة فيها «$text».")
                    return@async
                }
                binding?.mapView?.setHighlight(found.map { it.id }.toSet())
                binding?.mapView?.centerOn(found.first())
                toast("لقيت ${found.size} عقدة.")
            }
        }
    }

    private fun toast(text: String) {
        if (isAdded) Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }
}
