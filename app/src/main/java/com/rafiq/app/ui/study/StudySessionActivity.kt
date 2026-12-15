package com.rafiq.app.ui.study

import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import com.rafiq.app.R
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Card
import com.rafiq.app.data.Repo
import com.rafiq.app.data.Srs
import com.rafiq.app.databinding.ActivityStudySessionBinding
import com.rafiq.app.ui.BaseActivity
import com.rafiq.app.ui.Dialogs

/** Active recall: question first, answer hidden until asked for, then a rating that schedules the card. */
class StudySessionActivity : BaseActivity() {

    private lateinit var binding: ActivityStudySessionBinding
    private var cards: List<Card> = emptyList()
    private var index = 0
    private var good = 0
    private var again = 0
    private var sessionId: Long = -1
    private var answered = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudySessionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (answered > 0) {
                    Dialogs.confirm(this@StudySessionActivity, "تخرج من الجلسة؟", "اللي راجعته اتحفظ، والباقي هيفضل مستحق.", "اخرج") {
                        finishSession()
                    }
                } else {
                    finish()
                }
            }
        })

        Bg.async({ Repo.dueCards(limit = 60) }) { due ->
            cards = due
            if (due.isEmpty()) {
                binding.question.text = "مفيش بطاقات مستحقة دلوقتي."
                binding.answer.visibility = View.GONE
                binding.btnReveal.visibility = View.GONE
                binding.ratingRow.visibility = View.GONE
                binding.progressText.text = ""
            } else {
                Bg.async({ Repo.startSession() }) { id ->
                    sessionId = id
                    showCard()
                }
            }
        }

        binding.btnReveal.setOnClickListener { reveal() }
        binding.btnClose.setOnClickListener { finishSession() }
        binding.btnAgain.setOnClickListener { rate(Srs.AGAIN) }
        binding.btnHard.setOnClickListener { rate(Srs.HARD) }
        binding.btnGood.setOnClickListener { rate(Srs.GOOD) }
        binding.btnEasy.setOnClickListener { rate(Srs.EASY) }
    }

    private fun showCard() {
        val card = cards.getOrNull(index) ?: return finishSession()
        answered = index
        binding.question.text = card.front
        binding.answer.text = card.back
        binding.answer.visibility = View.GONE
        binding.btnReveal.visibility = View.VISIBLE
        binding.ratingRow.visibility = View.GONE
        binding.progressText.text = "${index + 1} / ${cards.size}"
        binding.progress.setProgressCompat(((index) * 100) / cards.size.coerceAtLeast(1), true)
    }

    private fun reveal() {
        binding.answer.visibility = View.VISIBLE
        binding.btnReveal.visibility = View.GONE
        binding.ratingRow.visibility = View.VISIBLE
    }

    private fun rate(rating: Int) {
        val card = cards.getOrNull(index) ?: return
        Bg.async({ Repo.rateCard(card, rating, sessionId.takeIf { it > 0 }) }) {
            if (rating == Srs.AGAIN) again++ else good++
            index++
            if (index >= cards.size) finishSession() else showCard()
        }
    }

    private fun finishSession() {
        val total = good + again
        if (sessionId > 0) {
            Bg.async({ Repo.finishSession(sessionId, total, good, again) }) {
                sessionId = -1
                showSummary(total)
            }
        } else {
            showSummary(total)
        }
    }

    private fun showSummary(total: Int) {
        if (total > 0) {
            binding.reward.visibility = View.VISIBLE
            binding.rewardFace.mood = 2
            binding.rewardFace.scaleX = 0.4f
            binding.rewardFace.scaleY = 0.4f
            binding.rewardFace.animate().scaleX(1f).scaleY(1f).setDuration(320).start()
        }
        binding.question.text = if (total == 0) {
            "مفيش حاجة اتراجعت."
        } else {
            "خلصت $total بطاقة. صح: $good · هتحتاج ترجع: $again"
        }
        binding.answer.text = if (again > 0) {
            "البطاقات اللي محتاجة ترجع هتظهرلك تاني قريب."
        } else {
            "تمام. المراجعة الجاية اتحددت على حسب إجابتك."
        }
        binding.answer.visibility = View.VISIBLE
        binding.btnReveal.visibility = View.GONE
        binding.ratingRow.visibility = View.GONE
        binding.progressText.text = "خلصت"
        binding.progress.setProgressCompat(100, true)
        binding.btnClose.text = "رجوع"
        binding.btnClose.setOnClickListener { finish() }
    }
}
