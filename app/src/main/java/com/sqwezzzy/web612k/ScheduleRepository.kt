package com.sqwezzzy.web612k

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class LessonItem(
    val subject: String,
    val teacher: String,
    val room: String,
    val time: String
)

object ScheduleRepository {
    private const val PREFS = "web612k_prefs"
    private const val KEY_JSON = "schedule_json"
    private const val KEY_URLS = "json_urls"

    private val DEFAULT_URLS = listOf(
        "https://cdn.jsdelivr.net/gh/sqwezzzy/emk-schedule@main/schedule.json",
        "https://sqwezzzy.github.io/emk-schedule/schedule.json",
        "https://raw.githubusercontent.com/sqwezzzy/emk-schedule/main/schedule.json"
    )

    private const val FALLBACK_JSON = """
    {
      "lessons": [
        {"subject": "Консульт. Математика 105", "teacher": "Патраков С.С.", "room": "105", "time": "08:30 – 10:05"},
        {"subject": "Литература 202", "teacher": "Мингажева Л.М.", "room": "202", "time": "10:15 – 11:50"}
      ]
    }
    """

    fun getUrls(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_URLS, null) ?: return DEFAULT_URLS
        val lines = raw.lines().map { it.trim() }.filter { it.startsWith("http") }
        return lines.ifEmpty { DEFAULT_URLS }
    }

    fun getUrlsText(context: Context): String = getUrls(context).joinToString("\n")

    fun saveUrlsText(context: Context, text: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_URLS, text).apply()
    }

    fun getCachedJson(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, FALLBACK_JSON.trimIndent()) ?: FALLBACK_JSON.trimIndent()

    fun saveJson(context: Context, json: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_JSON, json).apply()
    }

    fun parseLessons(jsonText: String): List<LessonItem> {
        return try {
            val root = JSONObject(jsonText)
            val arr: JSONArray = root.optJSONArray("lessons") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        LessonItem(
                            subject = obj.optString("subject", obj.optString("raw", "Пара")),
                            teacher = obj.optString("teacher", ""),
                            room = obj.optString("room", ""),
                            time = obj.optString("time", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun fetchAndCache(context: Context): Pair<List<LessonItem>, Boolean> {
        for (baseUrl in getUrls(context)) {
            try {
                val sep = if (baseUrl.contains("?")) "&" else "?"
                val conn = (URL("\$baseUrl\${sep}t=\${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val parsed = parseLessons(body)
                    if (parsed.isNotEmpty()) {
                        saveJson(context, body)
                        return parsed to false
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
        val cached = parseLessons(getCachedJson(context))
        return cached to true
    }
}
