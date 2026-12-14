package com.alexcantini.blockstv

import android.graphics.Canvas
import android.net.*
import android.view.KeyEvent.*
import android.view.View
import org.json.JSONObject
import java.util.UUID

internal enum class Stage { CLOSED, LOADING, EDIT, CONFIRM, OFFER, SENDING, LIST, ERROR }

internal class Leaderboard(
    private val view: View,
    private val atHome: () -> Boolean,
    private val home: () -> Unit
) {
    private val scores = Scores(view.context)
    private val panel = ScorePanel(view.resources)
    var state = Stage.CLOSED
        private set
    val visible get() = state != Stage.CLOSED
    private var generation = 0
    private var checking = false
    private var foreground = false
    var rows = emptyList<ScoreRow>()
        private set
    var rank = -1
        private set
    var message = 0
        private set
    var entry = ScoreEntry()
        private set
    var right = true
        private set
    var game: Match? = null
        private set
    var submission: String? = null
        private set
    private val retry = Runnable { checkPending() }

    private val network = view.context.getSystemService(ConnectivityManager::class.java)
    private val monitor = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                view.post { checkPending() }
        }
    }

    fun foreground(active: Boolean) {
        if (foreground == active) return
        if (active) {
            val filter = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            runCatching { network?.registerNetworkCallback(filter, monitor) }
        } else runCatching { network?.unregisterNetworkCallback(monitor) }
        foreground = active
        view.removeCallbacks(retry)
        if (active) checkPending()
    }

    // Only check a saved score from the idle home screen, never during play.
    fun checkPending() {
        view.removeCallbacks(retry)
        if (!foreground || visible || !atHome() || checking) return
        val saved = scores.pending() ?: return
        checking = true
        val token = generation
        fetch(null) { result ->
            checking = false
            if (token != generation || !foreground || visible || !atHome() || saved != scores.pending()) {
                checkPending()
            } else if (result == null) {
                view.postDelayed(retry, 15000L)
            } else if (saved.position(result.rows) >= 10) {
                scores.forget(saved)
            } else {
                reset(saved)
                qualify(result.rows, saved, true)
                view.invalidate()
            }
        }
    }

    private fun reset(match: Match?) {
        generation++
        entry = ScoreEntry()
        game = match
        submission = null
        rows = emptyList()
        rank = -1
        message = 0
        right = true
    }

    fun open(finished: GameEngine? = null) {
        reset(finished?.let { Match(UUID.randomUUID().toString(), it.score, it.lines, it.level) })
        request()
    }

    fun close() {
        reset(null)
        state = Stage.CLOSED
        view.invalidate()
    }

    private fun returnHome() {
        close()
        home()
    }

    fun back() {
        when (state) {
            Stage.EDIT -> {
                right = true
                state = Stage.CONFIRM
            }
            Stage.CONFIRM -> state = Stage.EDIT
            Stage.OFFER -> return // Explicit choice required before discarding a saved game.
            Stage.SENDING -> return
            Stage.LOADING -> if (game == null) returnHome()
            else -> returnHome()
        }
        view.invalidate()
    }

    fun key(code: Int, first: Boolean) {
        val dx = when (code) { KEYCODE_DPAD_LEFT -> -1; KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
        val dy = when (code) { KEYCODE_DPAD_UP -> -1; KEYCODE_DPAD_DOWN -> 1; else -> 0 }
        val ok = first && code in listOf(KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER, KEYCODE_DPAD_CENTER,
            KEYCODE_BUTTON_A, KEYCODE_BUTTON_B, KEYCODE_BUTTON_X, KEYCODE_BUTTON_Y)
        when (state) {
            Stage.EDIT -> when {
                dx != 0 || dy != 0 -> { entry.move(dx, dy); message = 0 }
                code == KEYCODE_DEL -> entry.delete()
                ok -> when (entry.focus) {
                    ScoreEntry.HOME -> back()
                    ScoreEntry.SEND -> {
                        val nick = entry.name.trim()
                        if (nick.isEmpty()) message = R.string.need_name
                        else {
                            val e = game ?: return
                            submission = JSONObject().put("game_id", e.id).put("nickname", nick)
                                .put("score", e.points).put("lines", e.lines).put("level", e.level).toString()
                            request()
                        }
                    }
                    else -> entry.type()
                }
            }
            Stage.CONFIRM, Stage.OFFER -> {
                if (dx != 0) right = dx > 0
                if (ok) {
                    val discard = if (state == Stage.CONFIRM) !right else right
                    if (discard) {
                        game?.let(scores::forget)
                        returnHome()
                    } else state = Stage.EDIT
                }
            }
            Stage.ERROR -> {
                if (dx != 0) right = dx > 0
                if (ok) {
                    if (right) returnHome() else request()
                }
            }
            Stage.LIST -> if (ok) returnHome()
            else -> return
        }
        view.invalidate()
    }

    private fun fetch(body: String?, done: (Scores.Result?) -> Unit) {
        Scores.executor.execute {
            val result = try { scores.fetch(body) } catch (_: Exception) { null }
            view.post { done(result) }
        }
    }

    private fun qualify(data: List<ScoreRow>, score: Match, saved: Boolean) {
        rank = score.position(data)
        rows = data.toMutableList().apply {
            add(rank, ScoreRow("", score.points, score.lines, ""))
        }.take(10)
        state = if (saved) Stage.OFFER else Stage.EDIT
        right = !saved
    }

    private fun request() {
        val token = ++generation
        val body = submission
        state = if (body == null) Stage.LOADING else Stage.SENDING
        view.invalidate()
        fetch(body) { result ->
            if (token != generation) return@fetch
            val score = game
            if (result == null) {
                if (score != null) scores.saveBest(score)
                state = Stage.ERROR
                right = false
            } else {
                rows = result.rows
                state = Stage.LIST
                if (body != null) {
                    score?.let(scores::forget)
                    rank = result.rank
                    message = if (rank >= 0) R.string.published else R.string.missed
                } else if (score != null) {
                    if (score.position(rows) < 10) qualify(rows, score, false)
                    else {
                        scores.forget(score)
                        // A previous offline score may still qualify even if this game does not.
                        val saved = scores.pending()
                        if (saved != null && saved.position(rows) < 10) {
                            val current = rows
                            reset(saved)
                            qualify(current, saved, true)
                        } else {
                            saved?.let(scores::forget)
                            close()
                        }
                    }
                }
            }
            view.invalidate()
        }
    }

    fun draw(canvas: Canvas) = panel.draw(canvas, this)
}
