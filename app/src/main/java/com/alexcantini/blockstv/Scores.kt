package com.alexcantini.blockstv

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

internal class Scores(context: Context) {
    private val prefs = context.getSharedPreferences("offline_best", Context.MODE_PRIVATE)

    fun pending(): Match? {
        val id = prefs.getString("id", null) ?: return null
        return Match(id, prefs.getInt("points", 0), prefs.getInt("lines", 0), prefs.getInt("level", 1))
    }

    fun saveBest(score: Match) {
        val old = pending()
        if (old == null || score.beats(old)) {
            prefs.edit().putString("id", score.id).putInt("points", score.points)
                .putInt("lines", score.lines).putInt("level", score.level).apply()
        }
    }

    fun forget(score: Match) {
        if (pending()?.id == score.id) prefs.edit().clear().apply()
    }

    data class Result(val rows: List<ScoreRow>, val rank: Int)

    companion object {
        val executor = Executors.newFixedThreadPool(2)
        private const val ENDPOINT = "https://blockstv-api.alex-cantini87.workers.dev/leaderboard"
    }

    fun fetch(body: String?): Result {
        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 4000
            conn.readTimeout = 5000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            if (body != null) {
                val bytes = body.toByteArray()
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(bytes) }
            }
            check(conn.responseCode == 200)
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            check(json.getBoolean("success"))
            val list = json.getJSONArray("leaderboard")
            val data = List(minOf(10, list.length())) {
                val row = list.getJSONObject(it)
                ScoreRow(row.getString("nickname").take(10), row.getInt("score"),
                    row.getInt("lines"), row.getString("created_at").take(10))
            }
            return Result(data, if (body == null) -1 else json.getInt("rank") - 1)
        } finally {
            conn.disconnect()
        }
    }
}
