package com.rafiq.app.data

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A small local spaced-repetition scheduler. No AI, no network, deterministic and tunable.
 * Ratings: 1 = again, 2 = hard, 3 = good, 4 = easy.
 */
object Srs {
    const val AGAIN = 1
    const val HARD = 2
    const val GOOD = 3
    const val EASY = 4

    const val MIN_EASE = 1.3
    const val MAX_EASE = 3.0
    private const val AGAIN_DELAY_MS = 10 * 60 * 1000L
    const val DAY_MS = 24 * 60 * 60 * 1000L

    data class Outcome(
        val ease: Double,
        val intervalDays: Int,
        val dueAt: Long,
        val reps: Int,
        val lapses: Int
    )

    fun review(card: Card, rating: Int, now: Long): Outcome {
        var ease = card.ease
        var reps = card.reps
        var lapses = card.lapses

        if (rating == AGAIN) {
            lapses += 1
            ease = max(MIN_EASE, ease - 0.2)
            return Outcome(ease, 0, now + AGAIN_DELAY_MS, reps, lapses)
        }

        ease = when (rating) {
            HARD -> max(MIN_EASE, ease - 0.15)
            EASY -> min(MAX_EASE, ease + 0.15)
            else -> ease
        }

        val interval = when {
            card.reps == 0 -> if (rating == EASY) 3 else 1
            rating == HARD -> max(1, (card.intervalDays * 1.2).roundToInt())
            rating == EASY -> max(1, (card.intervalDays * ease * 1.3).roundToInt())
            else -> max(1, (card.intervalDays * ease).roundToInt())
        }
        reps += 1
        return Outcome(ease, interval, now + interval * DAY_MS, reps, lapses)
    }
}
