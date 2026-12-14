package com.alexcantini.blockstv

internal data class Match(val id: String, val points: Int, val lines: Int, val level: Int) {
    fun beats(other: Match) = points > other.points || (points == other.points && lines > other.lines)
    fun position(rows: List<ScoreRow>) = rows.count {
        it.points > points || (it.points == points && it.lines >= lines)
    }
}

internal data class ScoreRow(val name: String, val points: Int, val lines: Int, val date: String)

internal class ScoreEntry {
    companion object {
        const val KEYS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        const val SPACE = 36
        const val DELETE = 37
        const val SEND = 38
        const val HOME = 39
    }

    var focus = 0
        private set
    var name = ""
        private set

    fun move(dx: Int, dy: Int) {
        val row = if (focus == HOME) 5 else focus / 9
        val col = if (row == 4) focus - SPACE else focus % 9
        focus = when {
            row == 5 -> if (dy < 0) DELETE else HOME
            row == 4 && dy > 0 -> HOME
            row == 4 && dy < 0 -> 28 + 3 * col
            row == 4 -> SPACE + (col + dx).coerceIn(0, 2)
            row == 3 && dy > 0 -> SPACE + col / 3
            else -> (row + dy).coerceAtLeast(0) * 9 + (col + dx).coerceIn(0, 8)
        }
    }

    fun delete() { name = name.dropLast(1) }

    fun type() {
        when {
            focus == DELETE -> delete()
            name.length == 10 -> return
            focus == SPACE && name.isNotEmpty() && !name.endsWith(' ') -> name += " "
            focus in KEYS.indices -> name += KEYS[focus]
        }
    }
}
