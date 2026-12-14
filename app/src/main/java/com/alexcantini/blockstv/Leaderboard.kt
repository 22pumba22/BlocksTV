package com.alexcantini.blockstv

import android.graphics.*
import android.view.KeyEvent.*
import android.view.View
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

internal class Leaderboard(private val view: View) {
    private data class Row(val name: String, val points: Int, val lines: Int, val date: String)
    private data class Result(val rows: List<Row>, val rank: Int)
    private enum class State { CLOSED, LOADING, EDIT, SENDING, LIST, ERROR }
    private var state = State.CLOSED
    val visible get() = state != State.CLOSED
    private var generation = 0
    private var rows = emptyList<Row>()
    private var rank = -1
    private var message = 0
    private var game: GameEngine? = null
    private var gameId = ""
    private val chars = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val name = CharArray(10)
    private var cursor = 0
    private var submission: String? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    companion object {
        private val executor = Executors.newFixedThreadPool(2)
        private const val ENDPOINT = "https://blockstv-api.alex-cantini87.workers.dev/leaderboard"
    }

    fun open(finished: GameEngine? = null) {
        game = finished
        gameId = UUID.randomUUID().toString()
        name.fill(' ')
        cursor = 0
        submission = null
        rows = emptyList()
        rank = -1
        message = 0
        request()
    }

    fun close() {
        generation++
        state = State.CLOSED
        game = null
        view.invalidate()
    }

    fun key(code: Int, first: Boolean) {
        when (code) {
            KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER, KEYCODE_DPAD_CENTER,
            KEYCODE_BUTTON_A, KEYCODE_BUTTON_B, KEYCODE_BUTTON_X, KEYCODE_BUTTON_Y -> {
                if (!first) return
                when (state) {
                    State.LIST -> close()
                    State.ERROR -> request()
                    State.EDIT -> {
                        val nick = String(name).trim()
                        if (nick.isEmpty()) return
                        val e = game ?: return
                        submission = JSONObject().put("game_id", gameId).put("nickname", nick)
                            .put("score", e.score).put("lines", e.lines).put("level", e.level).toString()
                        request()
                    }
                    else -> Unit
                }
            }
            else -> if (state == State.EDIT) {
                when (code) {
                    KEYCODE_DPAD_LEFT -> cursor = (cursor + 9) % 10
                    KEYCODE_DPAD_RIGHT -> cursor = (cursor + 1) % 10
                    KEYCODE_DPAD_UP, KEYCODE_DPAD_DOWN -> {
                        val delta = if (code == KEYCODE_DPAD_UP) 1 else -1
                        name[cursor] = chars[(chars.indexOf(name[cursor]) + delta + chars.length) % chars.length]
                    }
                }
                view.invalidate()
            }
        }
    }

    private fun request() {
        val token = ++generation
        val body = submission
        state = if (body == null) State.LOADING else State.SENDING
        view.invalidate()
        executor.execute {
            val result = try { fetch(body) } catch (_: Exception) { null }
            view.post {
                if (token != generation) return@post
                val e = game
                if (result == null) {
                    state = State.ERROR
                } else {
                    rows = result.rows
                    state = State.LIST
                    if (body != null) {
                        rank = result.rank
                        message = if (rank >= 0) R.string.published else R.string.missed
                    } else if (e != null) {
                        rank = rows.count { it.points > e.score || (it.points == e.score && it.lines >= e.lines) }
                        if (rank >= 10) return@post close()
                        state = State.EDIT
                        rows = rows.toMutableList().apply { add(rank, Row("", e.score, e.lines, "—")) }.take(10)
                    }
                }
                view.invalidate()
            }
        }
    }

    private fun fetch(body: String?): Result {
        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 4000
            conn.readTimeout = 5000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            if (body != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            check(conn.responseCode == 200)
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            check(json.getBoolean("success"))
            val list = json.getJSONArray("leaderboard")
            val data = List(minOf(10, list.length())) {
                val row = list.getJSONObject(it)
                Row(row.getString("nickname").take(10), row.getInt("score"),
                    row.getInt("lines"), row.getString("created_at").take(10))
            }
            return Result(data, if (body == null) -1 else json.getInt("rank") - 1)
        } finally {
            conn.disconnect()
        }
    }

    fun draw(c: Canvas) {
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        val cyan = Color.rgb(63, 221, 255)
        val gold = Color.rgb(255, 207, 72)
        val navy = Color.rgb(4, 10, 28)
        fun str(id: Int) = view.resources.getString(id)
        fun text(value: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE, limit: Float = .88f) {
            paint.textSize = h * size
            val length = paint.measureText(value)
            if (length > w * limit) paint.textSize *= w * limit / length
            paint.color = color
            c.drawText(value, x*w, y*h - (paint.ascent()+paint.descent())/2, paint)
        }
        c.drawColor(navy)
        text("TOP 10  ·  " + str(R.string.board), .5f, .083f, .056f, cyan)
        val editing = state == State.EDIT
        val status = when (state) {
            State.LOADING -> R.string.loading_board
            State.SENDING -> R.string.sending
            State.ERROR -> R.string.offline
            else -> if (rows.isEmpty()) R.string.empty_board else 0
        }
        if (status != 0) {
            text(str(status), .5f, .48f, .043f)
        } else {
            val xs = floatArrayOf(.105f, .30f, .515f, .665f, .825f)
            val widths = floatArrayOf(.07f, .26f, .145f, .115f, .18f)
            listOf("#", str(R.string.nick), str(R.string.score), str(R.string.lines), str(R.string.date))
                .forEachIndexed { i, label -> text(label, xs[i], .164f, .029f, cyan, widths[i]) }
            rows.forEachIndexed { i, row ->
                val y = .22f + i*.059f
                paint.color = when {
                    i == rank -> gold
                    i % 2 == 0 -> Color.rgb(16, 36, 68)
                    else -> Color.rgb(10, 24, 49)
                }
                c.drawRoundRect(w*.06f, (y-.027f)*h, w*.94f, (y+.027f)*h, h*.01f, h*.01f, paint)
                val nick = if (editing && i == rank) String(name).trim().ifEmpty { "…" } else row.name
                listOf((i+1).toString(), nick, row.points.toString(), row.lines.toString(), row.date)
                    .forEachIndexed { j, v ->
                        text(v, xs[j], y, .035f, if (i == rank) navy else Color.WHITE, widths[j])
                    }
            }
        }
        if (editing) {
            text(str(R.string.qualify), .5f, .812f, .029f, gold)
            name.forEachIndexed { i, ch ->
                val x = (.5f + (i-4.5f)*.044f)
                paint.color = if (cursor == i) cyan else Color.rgb(21, 46, 85)
                c.drawRoundRect(w*(x-.019f), h*.84f, w*(x+.019f), h*.901f, 6f, 6f, paint)
                text(if (ch == ' ') "_" else ch.toString(), x, .87f, .04f, if (cursor == i) navy else Color.WHITE)
            }
            text(str(R.string.controls_board), .5f, .937f, .029f)
        } else {
            if (message != 0) text(str(message), .5f, .83f, .035f, gold)
            text(str(R.string.close_board), .5f, .915f, .032f, cyan)
        }
    }
}
