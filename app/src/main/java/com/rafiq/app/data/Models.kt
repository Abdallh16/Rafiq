package com.rafiq.app.data

import androidx.annotation.ColorRes
import com.rafiq.app.R

data class Subject(val id: Long, val title: String, val color: Int, val createdAt: Long)

data class Chapter(
    val id: Long,
    val subjectId: Long,
    val title: String,
    val position: Int
)

data class Topic(
    val id: Long,
    val chapterId: Long,
    val title: String,
    val summary: String,
    val position: Int,
    val status: Int,
    val mastery: Int
)

data class ContentItem(
    val id: Long,
    val topicId: Long,
    val type: String,
    val content: String,
    val position: Int
)

data class Node(
    val id: Long,
    val subjectId: Long,
    val type: String,
    val title: String,
    val content: String,
    var x: Float,
    var y: Float,
    val topicId: Long?
)

data class Connection(
    val id: Long,
    val subjectId: Long,
    val fromNode: Long,
    val toNode: Long,
    val label: String
)

data class Card(
    val id: Long,
    val topicId: Long?,
    val nodeId: Long?,
    val front: String,
    val back: String,
    val ease: Double,
    val intervalDays: Int,
    val dueAt: Long,
    val reps: Int,
    val lapses: Int,
    val lastReviewedAt: Long
)

data class Stats(
    val subjects: Int = 0,
    val chapters: Int = 0,
    val topics: Int = 0,
    val studied: Int = 0,
    val dueCards: Int = 0,
    val totalCards: Int = 0,
    val masteryPercent: Int = 0,
    val nodes: Int = 0
)

data class SessionSummary(
    val total: Int,
    val good: Int,
    val again: Int,
    val startedAt: Long,
    val finishedAt: Long
)

/** Node kinds on the curriculum map. Keys are persisted, so they must never change. */
enum class NodeType(val key: String, val label: String, @ColorRes val colorRes: Int) {
    SUBJECT("subject", "مادة", R.color.node_subject),
    CHAPTER("chapter", "باب", R.color.node_chapter),
    TOPIC("topic", "موضوع", R.color.node_topic),
    DEFINITION("definition", "تعريف", R.color.node_definition),
    CONDITION("condition", "شرط", R.color.node_condition),
    PILLAR("pillar", "ركن", R.color.node_condition),
    ELEMENT("element", "عنصر", R.color.node_element),
    KIND("kind", "نوع", R.color.node_subject),
    EXCEPTION("exception", "استثناء", R.color.node_question),
    NOTE("note", "ملاحظة", R.color.node_note),
    QUESTION("question", "سؤال", R.color.node_question);

    companion object {
        fun from(key: String?): NodeType = entries.firstOrNull { it.key == key } ?: TOPIC
    }
}

/** Content item kinds inside a topic. Keys are persisted. */
enum class ItemType(val key: String, val label: String) {
    DEFINITION("definition", "تعريف"),
    PILLAR("pillar", "ركن"),
    CONDITION("condition", "شرط"),
    ELEMENT("element", "عنصر"),
    KIND("kind", "نوع"),
    EXCEPTION("exception", "استثناء"),
    NOTE("note", "ملاحظة"),
    QUESTION("question", "سؤال");

    companion object {
        fun from(key: String?): ItemType = entries.firstOrNull { it.key == key } ?: NOTE
    }
}
