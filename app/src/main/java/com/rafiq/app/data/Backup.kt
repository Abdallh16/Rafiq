package com.rafiq.app.data

import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Backup file format: one self-contained JSON document, written where the student chooses.
 * Nothing is uploaded anywhere. Restores are validated before a single row is touched.
 */
object Backup {

    const val APP_TAG = "rafiq"
    const val FORMAT = 1

    private val TABLES = listOf(
        "subjects", "chapters", "topics", "content_items", "nodes", "connections",
        "flashcards", "progress", "review_sessions", "review_log", "reminders", "settings"
    )

    data class Result(val ok: Boolean, val message: String, val counts: Map<String, Int> = emptyMap())

    fun export(context: android.content.Context): String {
        val db = RafiqDb.get(context).readableDatabase
        val tables = JSONObject()
        val counts = JSONObject()
        for (table in TABLES) {
            val rows = JSONArray()
            db.rawQuery("SELECT * FROM $table", null).use { c ->
                val columns = c.columnNames
                while (c.moveToNext()) {
                    val row = JSONArray()
                    for (col in columns) {
                        when (c.getType(c.getColumnIndexOrThrow(col))) {
                            Cursor.FIELD_TYPE_NULL -> row.put(JSONObject.NULL)
                            Cursor.FIELD_TYPE_INTEGER -> row.put(c.getLong(c.getColumnIndexOrThrow(col)))
                            Cursor.FIELD_TYPE_FLOAT -> row.put(c.getDouble(c.getColumnIndexOrThrow(col)))
                            else -> row.put(c.getString(c.getColumnIndexOrThrow(col)))
                        }
                    }
                    rows.put(row)
                }
            }
            tables.put(table, rows)
            counts.put(table, rows.length())
        }

        val root = JSONObject()
        root.put("app", APP_TAG)
        root.put("format", FORMAT)
        root.put("created_at", System.currentTimeMillis())
        root.put("tables", tables)
        root.put("counts", counts)
        root.put("checksum", checksum(tables))
        return root.toString(1)
    }

    fun import(context: android.content.Context, text: String): Result {
        val root = try {
            JSONObject(text)
        } catch (t: Throwable) {
            return Result(false, "الملف ليس نسخة احتياطية صالحة لرفيق.")
        }

        if (root.optString("app") != APP_TAG) {
            return Result(false, "الملف مش بتاع رفيق. اختر الملف الصح.")
        }
        val format = root.optInt("format", 0)
        if (format < 1 || format > FORMAT) {
            return Result(false, "إصدار النسخة ($format) غير مدعوم في التطبيق ده.")
        }
        val tables = root.optJSONObject("tables")
            ?: return Result(false, "النسخة ناقصة: مفيش بيانات جواها.")
        for (table in TABLES) {
            if (!tables.has(table)) return Result(false, "النسخة ناقصة جدول: $table.")
        }
        val stored = root.optString("checksum", "")
        if (stored.isEmpty() || stored != checksum(tables)) {
            return Result(false, "النسخة تالفة أو معدّلة. الاختبار فشل، ومفيش أي بيانات اتغيرت.")
        }

        val counts = HashMap<String, Int>()
        for (table in TABLES) {
            val rows = tables.optJSONArray(table) ?: return Result(false, "جدول $table غير صالح.")
            counts[table] = rows.length()
        }
        if ((counts["subjects"] ?: 0) == 0 && (counts["nodes"] ?: 0) == 0) {
            return Result(false, "النسخة مفيهاش أي محتوى. مش هستبدل بياناتك بملف فاضي.")
        }

        val db = RafiqDb.get(context).writableDatabase
        db.beginTransaction()
        try {
            for (table in TABLES.reversed()) db.delete(table, null, null)
            for (table in TABLES) {
                val rows = tables.getJSONArray(table)
                val columns = columnsOf(db, table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONArray(i)
                    if (row.length() != columns.size) {
                        throw IllegalStateException("صف غير متوافق في $table")
                    }
                    val values = android.content.ContentValues()
                    for (c in columns.indices) {
                        val value = row.get(c)
                        when (value) {
                            is Int, is Long -> values.put(columns[c], (value as Number).toLong())
                            is Double -> values.put(columns[c], value)
                            JSONObject.NULL -> values.putNull(columns[c])
                            else -> values.put(columns[c], value.toString())
                        }
                    }
                    db.insertOrThrow(table, null, values)
                }
            }
            db.setTransactionSuccessful()
        } catch (t: Throwable) {
            return Result(false, "الاستعادة فشلت: ${t.message ?: "خطأ غير معروف"}. بياناتك القديمة زي ما هي.")
        } finally {
            db.endTransaction()
        }

        Repo.prefs.load()
        return Result(true, "تمت الاستعادة", counts)
    }

    private fun columnsOf(db: android.database.sqlite.SQLiteDatabase, table: String): List<String> =
        db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            val out = ArrayList<String>()
            while (c.moveToNext()) out.add(c.getString(c.getColumnIndexOrThrow("name")))
            out
        }

    private fun checksum(tables: JSONObject): String {
        val sb = StringBuilder()
        for (table in TABLES) {
            val rows = tables.optJSONArray(table) ?: continue
            sb.append(table).append('|').append(rows.length()).append('\n')
            for (i in 0 until rows.length()) {
                val row = rows.getJSONArray(i)
                for (c in 0 until row.length()) {
                    val v = row.get(c)
                    sb.append(if (v == JSONObject.NULL) "\u0000" else v.toString())
                    sb.append('\u0001')
                }
                sb.append('\n')
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
