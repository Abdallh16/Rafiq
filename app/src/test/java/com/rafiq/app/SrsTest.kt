package com.rafiq.app

import com.rafiq.app.data.Card
import com.rafiq.app.data.Srs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsTest {

    private fun card(interval: Int = 0, reps: Int = 0, ease: Double = 2.5) = Card(
        id = 1, topicId = null, nodeId = null, front = "س", back = "ج",
        ease = ease, intervalDays = interval, dueAt = 0, reps = reps, lapses = 0, lastReviewedAt = 0
    )

    @Test
    fun againSchedulesTenMinutesLaterAndLowersEase() {
        val now = 1_000_000L
        val outcome = Srs.review(card(interval = 10, reps = 3), Srs.AGAIN, now)
        assertEquals(0, outcome.intervalDays)
        assertEquals(now + 10 * 60 * 1000L, outcome.dueAt)
        assertTrue(outcome.ease < 2.5)
        assertEquals(1, outcome.lapses)
    }

    @Test
    fun easeNeverGoesBelowFloor() {
        var ease = 2.5
        repeat(20) {
            ease = Srs.review(card(ease = ease), Srs.AGAIN, 0L).ease
        }
        assertEquals(Srs.MIN_EASE, ease, 0.0001)
    }

    @Test
    fun goodOnNewCardSchedulesOneDay() {
        val now = 5_000L
        val outcome = Srs.review(card(), Srs.GOOD, now)
        assertEquals(1, outcome.intervalDays)
        assertEquals(now + Srs.DAY_MS, outcome.dueAt)
        assertEquals(1, outcome.reps)
    }

    @Test
    fun easyOnNewCardSchedulesThreeDays() {
        val outcome = Srs.review(card(), Srs.EASY, 0L)
        assertEquals(3, outcome.intervalDays)
    }

    @Test
    fun goodGrowsIntervalByEase() {
        val outcome = Srs.review(card(interval = 10, reps = 2, ease = 2.5), Srs.GOOD, 0L)
        assertEquals(25, outcome.intervalDays)
    }

    @Test
    fun hardGrowsIntervalSlowly() {
        val outcome = Srs.review(card(interval = 10, reps = 2, ease = 2.5), Srs.HARD, 0L)
        assertEquals(12, outcome.intervalDays)
    }

    @Test
    fun intervalNeverDropsBelowOneDayForSuccessfulReviews() {
        val outcome = Srs.review(card(interval = 1, reps = 1, ease = 1.3), Srs.HARD, 0L)
        assertEquals(1, outcome.intervalDays)
    }
}
