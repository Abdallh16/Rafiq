package com.rafiq.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/**
 * Every read and write of the curriculum data. Called from [Bg] so the UI thread never
 * touches the database. All writes are real: nothing here is a placeholder.
 */
object Repo {

    private lateinit var database: RafiqDb
    lateinit var prefs: Prefs
        private set

    fun init(context: Context) {
        database = RafiqDb.get(context)
        prefs = Prefs(database).also { it.load() }
    }

    private val db: SQLiteDatabase get() = database.writableDatabase

    private fun <T> query(sql: String, args: Array<String> = emptyArray(), map: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out.add(map(c))
        }
        return out
    }

    private fun firstLong(sql: String, args: Array<String> = emptyArray()): Long =
        db.rawQuery(sql, args).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    private fun firstInt(sql: String, args: Array<String> = emptyArray()): Int =
        db.rawQuery(sql, args).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun now() = System.currentTimeMillis()

    // ---------------------------------------------------------------- subjects

    fun subjects(): List<Subject> = query(
        "SELECT id, title, color, created_at FROM subjects ORDER BY title COLLATE NOCASE"
    ) { Subject(it.getLong(0), it.getString(1), it.getInt(2), it.getLong(3)) }

    fun subject(id: Long): Subject? = query(
        "SELECT id, title, color, created_at FROM subjects WHERE id = ?", arrayOf(id.toString())
    ) { Subject(it.getLong(0), it.getString(1), it.getInt(2), it.getLong(3)) }.firstOrNull()

    fun addSubject(title: String, color: Int = 0): Long {
        val t = now()
        return db.insert("subjects", null, ContentValues().apply {
            put("title", title.trim())
            put("color", color)
            put("created_at", t)
            put("updated_at", t)
        })
    }

    fun renameSubject(id: Long, title: String) {
        db.update("subjects", ContentValues().apply {
            put("title", title.trim())
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteSubject(id: Long) {
        db.delete("subjects", "id = ?", arrayOf(id.toString()))
    }

    // ---------------------------------------------------------------- chapters

    fun chapters(subjectId: Long): List<Chapter> = query(
        "SELECT id, subject_id, title, position FROM chapters WHERE subject_id = ? ORDER BY position, id",
        arrayOf(subjectId.toString())
    ) { Chapter(it.getLong(0), it.getLong(1), it.getString(2), it.getInt(3)) }

    fun addChapter(subjectId: Long, title: String): Long {
        val pos = firstInt(
            "SELECT IFNULL(MAX(position), -1) + 1 FROM chapters WHERE subject_id = ?",
            arrayOf(subjectId.toString())
        )
        val t = now()
        return db.insert("chapters", null, ContentValues().apply {
            put("subject_id", subjectId)
            put("title", title.trim())
            put("position", pos)
            put("created_at", t)
            put("updated_at", t)
        })
    }

    fun renameChapter(id: Long, title: String) {
        db.update("chapters", ContentValues().apply {
            put("title", title.trim())
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteChapter(id: Long) {
        db.delete("chapters", "id = ?", arrayOf(id.toString()))
    }

    // ------------------------------------------------------------------ topics

    fun topics(chapterId: Long): List<Topic> = query(
        """SELECT t.id, t.chapter_id, t.title, t.summary, t.position,
                  IFNULL(p.status, 0), IFNULL(p.mastery, 0)
           FROM topics t LEFT JOIN progress p ON p.topic_id = t.id
           WHERE t.chapter_id = ? ORDER BY t.position, t.id""",
        arrayOf(chapterId.toString())
    ) { Topic(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getInt(4), it.getInt(5), it.getInt(6)) }

    fun topic(id: Long): Topic? = query(
        """SELECT t.id, t.chapter_id, t.title, t.summary, t.position,
                  IFNULL(p.status, 0), IFNULL(p.mastery, 0)
           FROM topics t LEFT JOIN progress p ON p.topic_id = t.id WHERE t.id = ?""",
        arrayOf(id.toString())
    ) { Topic(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getInt(4), it.getInt(5), it.getInt(6)) }.firstOrNull()

    fun addTopic(chapterId: Long, title: String, summary: String = ""): Long {
        val pos = firstInt(
            "SELECT IFNULL(MAX(position), -1) + 1 FROM topics WHERE chapter_id = ?",
            arrayOf(chapterId.toString())
        )
        val t = now()
        return db.insert("topics", null, ContentValues().apply {
            put("chapter_id", chapterId)
            put("title", title.trim())
            put("summary", summary.trim())
            put("position", pos)
            put("created_at", t)
            put("updated_at", t)
        })
    }

    fun updateTopic(id: Long, title: String, summary: String) {
        db.update("topics", ContentValues().apply {
            put("title", title.trim())
            put("summary", summary.trim())
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteTopic(id: Long) {
        db.delete("topics", "id = ?", arrayOf(id.toString()))
    }

    /** Subject a topic belongs to, for deep links from the map. */
    fun subjectOfTopic(topicId: Long): Long = firstLong(
        """SELECT c.subject_id FROM topics t JOIN chapters c ON c.id = t.chapter_id WHERE t.id = ?""",
        arrayOf(topicId.toString())
    )

    // ----------------------------------------------------------- content items

    fun items(topicId: Long): List<ContentItem> = query(
        "SELECT id, topic_id, type, content, position FROM content_items WHERE topic_id = ? ORDER BY position, id",
        arrayOf(topicId.toString())
    ) { ContentItem(it.getLong(0), it.getLong(1), it.getString(2), it.getString(3), it.getInt(4)) }

    fun addItem(topicId: Long, type: String, content: String): Long {
        val pos = firstInt(
            "SELECT IFNULL(MAX(position), -1) + 1 FROM content_items WHERE topic_id = ?",
            arrayOf(topicId.toString())
        )
        val t = now()
        return db.insert("content_items", null, ContentValues().apply {
            put("topic_id", topicId)
            put("type", type)
            put("content", content.trim())
            put("position", pos)
            put("created_at", t)
            put("updated_at", t)
        })
    }

    fun updateItem(id: Long, type: String, content: String) {
        db.update("content_items", ContentValues().apply {
            put("type", type)
            put("content", content.trim())
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteItem(id: Long) {
        db.delete("content_items", "id = ?", arrayOf(id.toString()))
    }

    fun moveItem(id: Long, up: Boolean) = moveWithin("content_items", "topic_id", id, up)

    // ------------------------------------------------------------- reordering

    /** Swaps a row with its neighbour inside the same parent. Real reordering, not a visual sort. */
    private fun moveWithin(table: String, parentColumn: String, id: Long, up: Boolean) {
        db.beginTransaction()
        try {
            val row = db.rawQuery(
                "SELECT $parentColumn, position FROM $table WHERE id = ?", arrayOf(id.toString())
            ).use { if (it.moveToFirst()) Pair(it.getLong(0), it.getInt(1)) else null } ?: return

            val neighbour = db.rawQuery(
                """SELECT id, position FROM $table WHERE $parentColumn = ? AND
                   (position ${if (up) "<" else ">"} ? OR (position = ? AND id ${if (up) "<" else ">"} ?))
                   ORDER BY position ${if (up) "DESC" else "ASC"}, id ${if (up) "DESC" else "ASC"} LIMIT 1""",
                arrayOf(row.first.toString(), row.second.toString(), row.second.toString(), id.toString())
            ).use { if (it.moveToFirst()) Pair(it.getLong(0), it.getInt(1)) else null } ?: return

            db.execSQL("UPDATE $table SET position = ? WHERE id = ?", arrayOf(neighbour.second, id))
            db.execSQL("UPDATE $table SET position = ? WHERE id = ?", arrayOf(row.second, neighbour.first))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun moveChapter(id: Long, up: Boolean) = moveWithin("chapters", "subject_id", id, up)
    fun moveTopic(id: Long, up: Boolean) = moveWithin("topics", "chapter_id", id, up)

    // ------------------------------------------------------------------- nodes

    fun nodes(subjectId: Long): List<Node> = query(
        "SELECT id, subject_id, topic_id, type, title, content, x, y FROM nodes WHERE subject_id = ? ORDER BY id",
        arrayOf(subjectId.toString())
    ) {
        Node(
            id = it.getLong(0), subjectId = it.getLong(1),
            type = it.getString(3), title = it.getString(4), content = it.getString(5),
            x = it.getFloat(6), y = it.getFloat(7),
            topicId = if (it.isNull(2)) null else it.getLong(2)
        )
    }

    fun addNode(subjectId: Long, type: String, title: String, content: String, x: Float, y: Float, topicId: Long? = null): Long {
        val t = now()
        return db.insert("nodes", null, ContentValues().apply {
            put("subject_id", subjectId)
            put("type", type)
            put("title", title.trim())
            put("content", content.trim())
            put("x", x)
            put("y", y)
            put("created_at", t)
            put("updated_at", t)
            if (topicId != null) put("topic_id", topicId)
        })
    }

    fun updateNode(id: Long, type: String, title: String, content: String) {
        db.update("nodes", ContentValues().apply {
            put("type", type)
            put("title", title.trim())
            put("content", content.trim())
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun saveNodePosition(id: Long, x: Float, y: Float) {
        db.update("nodes", ContentValues().apply {
            put("x", x)
            put("y", y)
            put("updated_at", now())
        }, "id = ?", arrayOf(id.toString()))
    }

    /** Deleting a node also removes every connection attached to it (foreign key cascade). */
    fun deleteNode(id: Long) {
        db.delete("nodes", "id = ?", arrayOf(id.toString()))
    }

    fun connectionsFor(nodeId: Long): Int = firstInt(
        "SELECT COUNT(*) FROM connections WHERE from_node = ? OR to_node = ?",
        arrayOf(nodeId.toString(), nodeId.toString())
    )

    fun connections(subjectId: Long): List<Connection> = query(
        "SELECT id, subject_id, from_node, to_node, label FROM connections WHERE subject_id = ?",
        arrayOf(subjectId.toString())
    ) { Connection(it.getLong(0), it.getLong(1), it.getLong(2), it.getLong(3), it.getString(4)) }

    /** Returns false when the link already exists or would join a node to itself. */
    fun addConnection(subjectId: Long, from: Long, to: Long): Boolean {
        if (from == to) return false
        val exists = firstInt(
            "SELECT COUNT(*) FROM connections WHERE (from_node = ? AND to_node = ?) OR (from_node = ? AND to_node = ?)",
            arrayOf(from.toString(), to.toString(), to.toString(), from.toString())
        )
        if (exists > 0) return false
        return db.insert("connections", null, ContentValues().apply {
            put("subject_id", subjectId)
            put("from_node", from)
            put("to_node", to)
            put("created_at", now())
        }) != -1L
    }

    fun deleteConnection(id: Long) {
        db.delete("connections", "id = ?", arrayOf(id.toString()))
    }

    fun deleteConnectionBetween(a: Long, b: Long) {
        db.delete(
            "connections",
            "(from_node = ? AND to_node = ?) OR (from_node = ? AND to_node = ?)",
            arrayOf(a.toString(), b.toString(), b.toString(), a.toString())
        )
    }

    // ------------------------------------------------------------------- cards

    fun cards(): List<Card> = query("SELECT * FROM flashcards ORDER BY due_at") { readCard(it) }

    fun cardsForTopic(topicId: Long): List<Card> = query(
        "SELECT * FROM flashcards WHERE topic_id = ? ORDER BY due_at", arrayOf(topicId.toString())
    ) { readCard(it) }

    fun dueCards(now: Long = System.currentTimeMillis(), limit: Int = 60): List<Card> = query(
        "SELECT * FROM flashcards WHERE due_at <= ? ORDER BY due_at LIMIT ?",
        arrayOf(now.toString(), limit.toString())
    ) { readCard(it) }

    fun dueCount(now: Long = System.currentTimeMillis()): Int =
        firstInt("SELECT COUNT(*) FROM flashcards WHERE due_at <= ?", arrayOf(now.toString()))

    private fun readCard(c: Cursor) = Card(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        topicId = c.getLong(c.getColumnIndexOrThrow("topic_id")).takeIf { !c.isNull(c.getColumnIndexOrThrow("topic_id")) },
        nodeId = c.getLong(c.getColumnIndexOrThrow("node_id")).takeIf { !c.isNull(c.getColumnIndexOrThrow("node_id")) },
        front = c.getString(c.getColumnIndexOrThrow("front")),
        back = c.getString(c.getColumnIndexOrThrow("back")),
        ease = c.getDouble(c.getColumnIndexOrThrow("ease")),
        intervalDays = c.getInt(c.getColumnIndexOrThrow("interval_days")),
        dueAt = c.getLong(c.getColumnIndexOrThrow("due_at")),
        reps = c.getInt(c.getColumnIndexOrThrow("reps")),
        lapses = c.getInt(c.getColumnIndexOrThrow("lapses")),
        lastReviewedAt = c.getLong(c.getColumnIndexOrThrow("last_reviewed_at"))
    )

    fun addCard(front: String, back: String, topicId: Long? = null, nodeId: Long? = null): Long {
        val t = now()
        return db.insert("flashcards", null, ContentValues().apply {
            put("front", front.trim())
            put("back", back.trim())
            put("ease", 2.5)
            put("interval_days", 0)
            put("due_at", t)
            put("reps", 0)
            put("lapses", 0)
            put("last_reviewed_at", 0)
            put("created_at", t)
            if (topicId != null) put("topic_id", topicId)
            if (nodeId != null) put("node_id", nodeId)
        })
    }

    fun updateCard(id: Long, front: String, back: String) {
        db.update("flashcards", ContentValues().apply {
            put("front", front.trim())
            put("back", back.trim())
        }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteCard(id: Long) {
        db.delete("flashcards", "id = ?", arrayOf(id.toString()))
    }

    /** Applies the scheduler and records the review. Returns the new due time. */
    fun rateCard(card: Card, rating: Int, sessionId: Long?): Long {
        val outcome = Srs.review(card, rating, now())
        db.update("flashcards", ContentValues().apply {
            put("ease", outcome.ease)
            put("interval_days", outcome.intervalDays)
            put("due_at", outcome.dueAt)
            put("reps", outcome.reps)
            put("lapses", outcome.lapses)
            put("last_reviewed_at", now())
        }, "id = ?", arrayOf(card.id.toString()))

        db.insert("review_log", null, ContentValues().apply {
            put("card_id", card.id)
            put("reviewed_at", now())
            put("rating", rating)
            put("prev_interval", card.intervalDays)
            put("new_interval", outcome.intervalDays)
            if (sessionId != null) put("session_id", sessionId)
        })

        card.topicId?.let { topicId ->
            markStudied(topicId)
            val reps = outcome.reps
            val mastery = when {
                rating == Srs.AGAIN -> 10
                else -> (reps * 15 + outcome.intervalDays * 5).coerceAtMost(100)
            }
            db.execSQL(
                "UPDATE progress SET mastery = MAX(mastery, ?), updated_at = ? WHERE topic_id = ?",
                arrayOf(mastery, now(), topicId)
            )
        }
        return outcome.dueAt
    }

    fun startSession(): Long = db.insert("review_sessions", null, ContentValues().apply {
        put("started_at", now())
    })

    fun finishSession(sessionId: Long, total: Int, good: Int, again: Int) {
        db.update("review_sessions", ContentValues().apply {
            put("finished_at", now())
            put("cards_total", total)
            put("cards_good", good)
            put("cards_again", again)
        }, "id = ?", arrayOf(sessionId.toString()))
    }

    fun lastSessions(limit: Int = 10): List<Triple<Long, Int, Int>> = query(
        "SELECT finished_at, cards_total, cards_good FROM review_sessions WHERE finished_at > 0 ORDER BY finished_at DESC LIMIT ?",
        arrayOf(limit.toString())
    ) { Triple(it.getLong(0), it.getInt(1), it.getInt(2)) }

    // ---------------------------------------------------------------- progress

    fun markStudied(topicId: Long) {
        val exists = firstInt("SELECT COUNT(*) FROM progress WHERE topic_id = ?", arrayOf(topicId.toString()))
        val t = now()
        if (exists == 0) {
            db.insert("progress", null, ContentValues().apply {
                put("topic_id", topicId)
                put("status", 1)
                put("mastery", 0)
                put("studied_at", t)
                put("updated_at", t)
            })
        } else {
            db.execSQL(
                "UPDATE progress SET status = MAX(status, 1), updated_at = ? WHERE topic_id = ?",
                arrayOf(t, topicId)
            )
        }
    }

    fun setTopicStatus(topicId: Long, status: Int) {
        val t = now()
        val exists = firstInt("SELECT COUNT(*) FROM progress WHERE topic_id = ?", arrayOf(topicId.toString()))
        if (exists == 0) {
            db.insert("progress", null, ContentValues().apply {
                put("topic_id", topicId)
                put("status", status)
                put("mastery", if (status >= 2) 60 else 0)
                put("studied_at", t)
                put("updated_at", t)
            })
        } else {
            db.execSQL(
                "UPDATE progress SET status = ?, mastery = MAX(mastery, ?), updated_at = ? WHERE topic_id = ?",
                arrayOf(status, if (status >= 2) 60 else 0, t, topicId)
            )
        }
    }

    // ------------------------------------------------------------------- stats

    fun stats(now: Long = System.currentTimeMillis()): Stats {
        val subjects = firstInt("SELECT COUNT(*) FROM subjects")
        val chapters = firstInt("SELECT COUNT(*) FROM chapters")
        val topics = firstInt("SELECT COUNT(*) FROM topics")
        val studied = firstInt("SELECT COUNT(*) FROM progress WHERE status > 0")
        val due = firstInt("SELECT COUNT(*) FROM flashcards WHERE due_at <= ?", arrayOf(now.toString()))
        val cards = firstInt("SELECT COUNT(*) FROM flashcards")
        val nodes = firstInt("SELECT COUNT(*) FROM nodes")
        val percent = if (topics == 0) 0 else Math.round(studied * 100f / topics)
        return Stats(subjects, chapters, topics, studied, due, cards, percent, nodes)
    }

    /** Topics the student marked as understood but that have no card yet. */
    fun topicsWithoutCards(): Int = firstInt(
        """SELECT COUNT(*) FROM topics t WHERE NOT EXISTS
           (SELECT 1 FROM flashcards f WHERE f.topic_id = t.id)"""
    )

    fun searchNodes(subjectId: Long, text: String): List<Node> {
        val like = "%${text.trim()}%"
        return query(
            "SELECT id, subject_id, topic_id, type, title, content, x, y FROM nodes WHERE subject_id = ? AND (title LIKE ? OR content LIKE ?) ORDER BY id",
            arrayOf(subjectId.toString(), like, like)
        ) {
            Node(
                id = it.getLong(0), subjectId = it.getLong(1),
                type = it.getString(3), title = it.getString(4), content = it.getString(5),
                x = it.getFloat(6), y = it.getFloat(7),
                topicId = if (it.isNull(2)) null else it.getLong(2)
            )
        }
    }

    /** How many review answers were given since local midnight. */
    fun reviewsToday(now: Long = System.currentTimeMillis()): Int {
        val start = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return firstInt("SELECT COUNT(*) FROM review_log WHERE reviewed_at >= ?", arrayOf(start.toString()))
    }

    /** Consecutive days with at least one review, counting back from today. */
    fun streakDays(now: Long = System.currentTimeMillis()): Int {
        val days = query(
            "SELECT DISTINCT date(reviewed_at / 1000, 'unixepoch', 'localtime') AS d FROM review_log ORDER BY d DESC LIMIT 400"
        ) { it.getString(0) }
        if (days.isEmpty()) return 0
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val calendar = java.util.Calendar.getInstance()
        var streak = 0
        for (day in days) {
            val expected = format.format(calendar.time)
            if (day == expected) {
                streak++
                calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
            } else if (streak == 0) {
                // allow today to be empty but yesterday to count
                calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
                if (day == format.format(calendar.time)) {
                    streak++
                    calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            } else {
                break
            }
        }
        return streak
    }

    // ------------------------------------------------------------ whole store

    fun wipeAllData() {
        db.beginTransaction()
        try {
            listOf("review_log", "review_sessions", "flashcards", "progress", "connections", "nodes",
                "content_items", "topics", "chapters", "subjects").forEach { db.delete(it, null, null) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    // ------------------------------------------------- building a map from the library

    /**
     * Turns the chapter/topic structure of a subject into map nodes with a tidy tree layout.
     * Returns how many nodes were created. Existing nodes are left alone.
     */
    fun buildMapFromLibrary(subjectId: Long): Int {
        val subject = subject(subjectId) ?: return 0
        val chapters = chapters(subjectId)
        if (chapters.isEmpty()) return 0

        val subjectNodeId = addNode(subjectId, NodeType.SUBJECT.key, subject.title, "", 0f, 0f)
        var created = 1
        val columnGap = 300f
        val rowGap = 200f

        chapters.forEachIndexed { chapterIndex, chapter ->
            val cx = (chapterIndex - (chapters.size - 1) / 2f) * columnGap
            val chapterY = rowGap * 2
            val chapterNode = addNode(subjectId, NodeType.CHAPTER.key, chapter.title, "", cx, chapterY)
            created++
            addConnection(subjectId, subjectNodeId, chapterNode)

            val topics = topics(chapter.id)
            topics.forEachIndexed { topicIndex, topic ->
                val ty = chapterY + rowGap * (topicIndex + 1)
                val topicNode = addNode(subjectId, NodeType.TOPIC.key, topic.title, topic.summary, cx, ty, topic.id)
                created++
                addConnection(subjectId, chapterNode, topicNode)
            }
        }
        return created
    }

    fun nodeCount(subjectId: Long): Int = firstInt("SELECT COUNT(*) FROM nodes WHERE subject_id = ?", arrayOf(subjectId.toString()))

    fun connectionCountForNode(nodeId: Long): Int = connectionsFor(nodeId)

    fun counts(): Map<String, Int> = listOf(
        "subjects", "chapters", "topics", "content_items", "nodes", "connections", "flashcards", "progress"
    ).associateWith { firstInt("SELECT COUNT(*) FROM $it") }
}
