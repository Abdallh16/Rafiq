package com.rafiq.app.ui.study

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.rafiq.app.R
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Card
import com.rafiq.app.data.Repo
import com.rafiq.app.data.Srs
import com.rafiq.app.databinding.FragmentStudyBinding
import com.rafiq.app.databinding.ItemCardBinding
import com.rafiq.app.ui.Dialogs
import com.rafiq.app.util.Dates

class StudyFragment : Fragment() {

    private var binding: FragmentStudyBinding? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = FragmentStudyBinding.inflate(inflater, container, false)
        binding = b
        b.btnStart.setOnClickListener { startSession() }
        b.btnNewCard.setOnClickListener { newCard() }
        b.btnFromLibrary.setOnClickListener { fromLibrary() }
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
            val due = Repo.dueCards()
            val all = Repo.cards()
            Triple(due, all, Pair(Repo.reviewsToday(), Repo.streakDays()))
        }) { (due, all, progress) ->
            val b = binding ?: return@async
            val today = progress.first
            val streak = progress.second
            android.animation.ValueAnimator.ofInt(0, due.size).apply {
                duration = 450
                addUpdateListener { b.dueCount.text = it.animatedValue.toString() }
                start()
            }
            val goal = 20
            b.goalLine.text = "النهاردة: $today من $goal · ${if (streak > 0) "$streak يوم متواصل" else "ابدأ سلسلة"}"
            b.goalProgress.setProgressCompat(((today * 100) / goal).coerceIn(0, 100), true)

            val next = due.firstOrNull()
            if (next == null) {
                b.peekCard.visibility = View.GONE
            } else {
                b.peekCard.visibility = View.VISIBLE
                b.peekQuestion.text = next.front
            }
            b.face.mood = when {
                today >= goal -> 2
                streak > 0 -> 1
                else -> 0
            }
            b.dueNote.text = when {
                all.isEmpty() -> "لسه مفيش بطاقات. ابدأ ببطاقة واحدة."
                due.isEmpty() -> "مفيش مراجعات مستحقة دلوقتي. أقرب مراجعة ${nextDue(all)}."
                else -> "جاهزة للمراجعة الآن."
            }
            b.btnStart.isEnabled = due.isNotEmpty()
            b.cardsCount.text = "كل البطاقات: ${all.size}"
            b.greeting.text = when {
                all.isEmpty() -> "هنبدأ بالبطاقات. البطاقة سؤال قصير وإجابة، ورفيق بيراجعها معاك على فترات."
                due.isNotEmpty() -> "عندك ${due.size} بطاقة مستحقة. نبدأ؟"
                else -> "خلصت اللي عليك. أرجع بكرة أو ضيف بطاقة جديدة."
            }

            b.cardsContainer.removeAllViews()
            for (card in all.take(30)) {
                val row = ItemCardBinding.inflate(layoutInflater, b.cardsContainer, false)
                row.front.text = card.front
                row.back.text = card.back
                row.due.text = Dates.dueLabel(card.dueAt)
                row.more.setOnClickListener { cardMenu(card) }
                row.root.setOnClickListener { cardMenu(card) }
                b.cardsContainer.addView(row.root)
                if (b.cardsContainer.childCount == 1) {
                    b.cardsContainer.layoutAnimation = android.view.animation.AnimationUtils.loadLayoutAnimation(
                        requireContext(), R.anim.layout_fall_down
                    )
                    b.cardsContainer.scheduleLayoutAnimation()
                }
            }
            b.emptyCards.visibility = if (all.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun nextDue(all: List<Card>): String {
        val next = all.minByOrNull { it.dueAt }?.dueAt ?: return "—"
        return Dates.dueLabel(next)
    }

    private fun startSession() {
        startActivity(Intent(requireContext(), StudySessionActivity::class.java))
    }

    private fun newCard() {
        Dialogs.text(requireContext(), "بطاقة جديدة", "السؤال", multiline = false, positive = "التالي") { front ->
            Dialogs.text(requireContext(), "الإجابة", "الإجابة", multiline = true) { back ->
                Bg.async({ Repo.addCard(front, back) }) { refresh() }
            }
        }
    }

    private fun cardMenu(card: Card) {
        Dialogs.choose(requireContext(), card.front, listOf("تعديل", "حذف")) { index ->
            if (index == 0) {
                Dialogs.text(requireContext(), "تعديل السؤال", "السؤال", card.front) { front ->
                    Dialogs.text(requireContext(), "الإجابة", "الإجابة", card.back, multiline = true) { back ->
                        Bg.async({ Repo.updateCard(card.id, front, back) }) { refresh() }
                    }
                }
            } else {
                Dialogs.confirm(requireContext(), "حذف البطاقة؟", card.front, "احذف") {
                    Bg.async({ Repo.deleteCard(card.id) }) { refresh() }
                }
            }
        }
    }

    private fun fromLibrary() {
        Bg.async({
            val topics = ArrayList<Triple<Long, String, Int>>()
            for (subject in Repo.subjects()) {
                for (chapter in Repo.chapters(subject.id)) {
                    for (topic in Repo.topics(chapter.id)) {
                        topics.add(Triple(topic.id, topic.title, Repo.items(topic.id).size))
                    }
                }
            }
            topics
        }) { topics ->
            if (topics.isEmpty()) {
                toast("مفيش موضوعات في المكتبة. ضيف موضوع الأول.")
                return@async
            }
            Dialogs.choose(requireContext(), "اختار موضوع", topics.map { "${it.second} (${it.third})" }) { index ->
                val topicId = topics[index].first
                Bg.async({ Repo.items(topicId) }) { items ->
                    if (items.isEmpty()) {
                        toast("الموضوع ده مفيهوش عناصر.")
                        return@async
                    }
                    Dialogs.choose(requireContext(), "اختار عنصر", items.map { it.content.take(60) }) { itemIndex ->
                        val item = items[itemIndex]
                        Dialogs.text(
                            requireContext(),
                            "بطاقة من المكتبة",
                            "السؤال",
                            "${topics[index].second} — ${com.rafiq.app.data.ItemType.from(item.type).label}"
                        ) { front ->
                            Dialogs.text(requireContext(), "الإجابة", "الإجابة", item.content, multiline = true) { back ->
                                Bg.async({ Repo.addCard(front, back, topicId = topicId) }) { refresh() }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun toast(text: String) {
        if (isAdded) Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }
}
