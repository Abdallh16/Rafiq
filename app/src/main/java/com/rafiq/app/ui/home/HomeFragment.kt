package com.rafiq.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.rafiq.app.R
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Repo
import com.rafiq.app.data.Stats
import com.rafiq.app.databinding.FragmentHomeBinding
import com.rafiq.app.databinding.ItemSubjectBinding
import com.rafiq.app.ui.Dialogs
import com.rafiq.app.ui.MainActivity

class HomeFragment : Fragment() {

    private var binding: FragmentHomeBinding? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = FragmentHomeBinding.inflate(inflater, container, false)
        binding = b
        return b.root
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    private fun refresh() {
        Bg.async({
            val stats = Repo.stats()
            val streak = Repo.streakDays()
            val today = Repo.reviewsToday()
            val all = Repo.subjects()
            val chapters = all.associate { it.id to Repo.chapters(it.id).size }
            HomeData(stats, all.take(4).map { it to (chapters[it.id] ?: 0) }, all.size, streak, today)
        }) { data ->
            val b = binding ?: return@async
            bind(b, data.stats, data.subjects, data.total, data.streak, data.today)
        }
    }

    private data class HomeData(
        val stats: Stats,
        val subjects: List<Pair<com.rafiq.app.data.Subject, Int>>,
        val total: Int,
        val streak: Int,
        val today: Int
    )

    private fun bind(
        b: FragmentHomeBinding,
        stats: Stats,
        subjects: List<Pair<com.rafiq.app.data.Subject, Int>>,
        totalSubjects: Int,
        streak: Int,
        today: Int
    ) {
        countUp(b.statSubjects, stats.subjects)
        countUp(b.statTopics, stats.topics)
        countUp(b.statDue, stats.dueCards)

        b.streak.visibility = if (streak > 0) View.VISIBLE else View.GONE
        b.streak.text = if (streak == 1) "يوم واحد متواصل" else "$streak أيام متواصلة"
        val goal = 20
        b.goalText.text = if (today >= goal) {
            "هدف النهاردة خلص: $today مراجعة."
        } else {
            "هدف النهاردة: $today من $goal مراجعة"
        }
        b.face.mood = when {
            today >= goal -> 2
            streak > 0 -> 1
            else -> 0
        }
        b.progress.setProgressCompat(stats.masteryPercent, true)
        b.progressNote.text = if (stats.topics == 0) {
            "الإنجاز بيتحسب من شغلك الحقيقي، مش من بيانات جاهزة."
        } else {
            "خلصت ${stats.studied} من ${stats.topics} موضوع · ${stats.masteryPercent}%"
        }

        b.greeting.text = greeting(stats)

        val empty = stats.subjects == 0
        b.emptyCard.visibility = if (empty) View.VISIBLE else View.GONE
        b.subjectsHeader.visibility = if (empty) View.GONE else View.VISIBLE
        b.subjectsContainer.visibility = if (empty) View.GONE else View.VISIBLE

        b.btnAddSubject.setOnClickListener { addSubject() }
        b.btnImport.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.rafiq.app.importer.ImportActivity::class.java))
        }
        b.btnAllSubjects.setOnClickListener {
            (activity as? MainActivity)?.selectTab(R.id.nav_library)
        }

        b.subjectsContainer.removeAllViews()
        for ((subject, chapterCount) in subjects) {
            val row = ItemSubjectBinding.inflate(layoutInflater, b.subjectsContainer, false)
            row.title.text = subject.title
            row.subtitle.text = "$chapterCount باب"
            row.more.visibility = View.GONE
            row.root.setOnClickListener { (activity as? MainActivity)?.selectTab(R.id.nav_library) }
            b.subjectsContainer.addView(row.root)
        }
        if (totalSubjects > subjects.size) {
            val more = android.widget.TextView(requireContext()).apply {
                text = "و${totalSubjects - subjects.size} مواد تانية"
                setPadding(0, 8, 0, 8)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            }
            b.subjectsContainer.addView(more)
        }
    }

    private fun countUp(view: android.widget.TextView, target: Int) {
        android.animation.ValueAnimator.ofInt(0, target).apply {
            duration = 550
            addUpdateListener { view.text = it.animatedValue.toString() }
            start()
        }
    }

    private fun greeting(stats: Stats): String = when {
        stats.subjects == 0 -> "أهلًا، أنا رفيق. ابدأ بأول مادة، وبعدها نبني الخريطة مع بعض."
        stats.dueCards > 0 -> "عندك ${stats.dueCards} مراجعة مستحقة. نبدأ بيهم؟"
        stats.studied > 0 -> "شغلك ماشي. مفيش مراجعات مستحقة دلوقتي، تقدر تكمل في موضوع جديد."
        else -> "المادة موجودة. ضيف الأبواب والموضوعات، وبعدها افتح الخريطة."
    }

    private fun addSubject() {
        Dialogs.text(requireContext(), "مادة جديدة", "اسم المادة، مثال: القانون المدني") { title ->
            Bg.async({
                val id = Repo.addSubject(title)
                id
            }) {
                refresh()
                (activity as? MainActivity)?.selectTab(R.id.nav_library)
            }
        }
    }
}
