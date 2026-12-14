package com.alexcantini.blockstv

import android.content.res.Resources
import android.graphics.*
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

/** Layout coordinates match the 1440 × 810 TV mockup. */
internal class ScorePanel(private val res: Resources) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private var target: Canvas? = null
    private val c get() = checkNotNull(target)
    private val cyan = 0xff47e6ff.toInt()
    private val white = 0xfff4f8ff.toInt()
    private val muted = 0xffacc4df.toInt()
    private val navy = 0xff071126.toInt()
    private val pink = 0xffff70c9.toInt()
    private val blue = 0xff101d39.toInt()
    private val bg = RadialGradient(1008f, 0f, 1300f, 0xff123f73.toInt(), 0xff050b1b.toInt(), Shader.TileMode.CLAMP)
    private fun str(id: Int) = res.getString(id)
    private fun num(n: Int) = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

    private fun text(x: Int, y: Int, value: String, size: Int, width: Int,
                     color: Int = white, align: Paint.Align = Paint.Align.CENTER) {
        p.color = color
        p.textAlign = align
        p.textSize = size.toFloat()
        val length = p.measureText(value)
        if (length > width) p.textSize *= width / length
        c.drawText(value, x.toFloat(), y - (p.ascent() + p.descent()) / 2f, p)
    }

    private fun box(x: Int, y: Int, w: Int, h: Int, fill: Int, r: Int = 10, border: Int = 0, stroke: Int = 2) {
        p.color = fill
        val rect = RectF(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat())
        c.drawRoundRect(rect, r.toFloat(), r.toFloat(), p)
        if (border != 0) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke.toFloat()
            p.color = border
            c.drawRoundRect(rect, r.toFloat(), r.toFloat(), p)
            p.style = Paint.Style.FILL
        }
    }

    private fun symbol(x: Int, y: Int, color: Int, vararg lines: IntArray) {
        p.color = color
        p.strokeWidth = 3f
        p.style = Paint.Style.STROKE
        for (line in lines) {
            val path = Path()
            path.moveTo((x+line[0]).toFloat(), (y+line[1]).toFloat())
            for (i in 2 until line.size step 2) path.lineTo((x+line[i]).toFloat(), (y+line[i+1]).toFloat())
            c.drawPath(path,p)
        }
        p.style = Paint.Style.FILL
    }

    private fun button(x: Int, y: Int, w: Int, h: Int, label: String, selected: Boolean,
                       fill: Int = 0xff213452.toInt(), ink: Int = white, edge: Int = 0xff3a5071.toInt()) {
        box(x,y,w,h,if (selected) cyan else fill,8,if (selected) white else edge,if (selected) 4 else 1)
        text(x+w/2,y+h/2,label,23,w-14,if (selected) navy else ink)
    }

    private fun header() {
        p.shader = bg
        c.drawRect(0f,0f,1440f,810f,p)
        p.shader = null
        p.color = 0x16799cff
        p.strokeWidth = 1f
        for (i in 0..1440 step 45) c.drawLine(i.toFloat(),0f,i.toFloat(),810f,p)
        for (i in 0..810 step 45) c.drawLine(0f,i.toFloat(),1440f,i.toFloat(),p)
        for (i in 0..3) box(if (i==3) 81 else 61+i*20, if (i==3) 61 else 41,18,18,cyan,3)
        text(137,59,"BLOCKS",28,107,white,Paint.Align.LEFT)
        text(246,59,"TV",28,50,cyan,Paint.Align.LEFT)
        text(720,60,str(R.string.world),40,805)
        text(720,116,str(R.string.rules),24,1300)
    }

    private fun date(value: String): String {
        if (value.isEmpty()) return SimpleDateFormat("dd/MM/yy",Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        if (value.length < 10) return "—"
        return value.substring(8,10) + "/" + value.substring(5,7) + "/" + value.substring(2,4)
    }

    private fun table(b: Leaderboard, edit: Boolean) {
        val x = if (edit) 57 else 157
        val w = if (edit) 775 else 1126
        box(x,163,w,552,0xff09162d.toInt(),21,0xff2d6c9a.toInt())
        val cols = listOf(.065,.14,.57,.69,.875).map { x+20+((w-40)*it).toInt() }
        val widths = listOf(48, (w*.245).toInt(), (w*.15).toInt(), (w*.11).toInt(), (w*.18).toInt())
        fun cell(j: Int, y: Int, label: String, size: Int, color: Int) {
            val align = when (j) { 1 -> Paint.Align.LEFT; 2 -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
            text(cols[j],y,label,size,widths[j],color,align)
        }
        listOf("#",str(R.string.nick),str(R.string.score),str(R.string.lines),str(R.string.date))
            .forEachIndexed { j, v -> cell(j,198,v,19,muted) }
        if (b.rows.isEmpty()) text(720,430,str(R.string.empty_board),32,930)
        b.rows.forEachIndexed { i, row ->
            val y = 238+i*48
            val active = i == b.rank
            box(x+20,y-22,w-40,44,when {
                active -> cyan
                i%2 == 0 -> 0xff162846.toInt()
                else -> 0xff101e38.toInt()
            },9)
            val nick = if (active && edit) b.entry.name.ifEmpty { "…" } else row.name
            listOf((i+1).toString(),nick + if (active) " · " + str(R.string.you) else "",
                num(row.points),num(row.lines),date(row.date)).forEachIndexed { j,v ->
                val color = when {
                    active -> navy
                    j==0 && i < 3 -> intArrayOf(0xffffd664.toInt(),0xffcedef9.toInt(),0xffffa16c.toInt())[i]
                    j==2 -> cyan
                    j==4 -> muted
                    else -> white
                }
                cell(j,y,v,if (j==4) 21 else 23,color)
            }
        }
    }

    private fun keyboard(b: Leaderboard) {
        val entry = b.entry
        val focus = entry.focus
        box(856,163,527,552,blue,21,cyan)
        text(884,210,res.getString(R.string.place,b.rank+1),34,206,cyan,Paint.Align.LEFT)
        text(1355,211,num(b.game!!.points)+" "+str(R.string.score),25,252,white,Paint.Align.RIGHT)
        text(884,263,str(if (b.message == 0) R.string.choose_name else b.message),24,470,
            if (b.message==0) white else pink,Paint.Align.LEFT)
        box(884,296,470,61,0xff081225.toInt(),10,cyan)
        text(902,326,entry.name,30,328,white,Paint.Align.LEFT)
        box(905+p.measureText(entry.name).toInt(),310,3,33,cyan,1)
        text(1338,326,entry.name.length.toString()+" / 10",20,112,muted,Paint.Align.RIGHT)
        ScoreEntry.KEYS.forEachIndexed { i, ch ->
            button(884+i%9*53,382+i/9*62,47,56,ch.toString(),focus==i)
        }
        button(884,634,117,52,str(R.string.space_key),focus==ScoreEntry.SPACE)
        val del = focus == ScoreEntry.DELETE
        val color = if (del) navy else pink
        box(1009,634,169,52,if (del) cyan else 0xff321d39.toInt(),9,if (del) white else pink,if (del) 4 else 1)
        symbol(1024,660,color,intArrayOf(0,0,10,-11,31,-11,31,11,10,11,0,0),
            intArrayOf(14,-5,24,5),intArrayOf(14,5,24,-5))
        text(1116,660,str(R.string.delete_key),21,106,color)
        button(1186,634,168,52,str(R.string.publish),focus==ScoreEntry.SEND,
            if (focus==ScoreEntry.HOME) blue else cyan,if (focus==ScoreEntry.HOME) white else navy,cyan)
    }

    private fun home(selected: Boolean) {
        val ink = if (selected) navy else white
        box(582,730,276,59,if (selected) cyan else 0xff142d4b.toInt(),13,if (selected) white else cyan,if (selected) 4 else 2)
        symbol(639,759,if (selected) navy else cyan,intArrayOf(0,0,15,-13,30,0),
            intArrayOf(4,-3,4,12,12,12,12,3,18,3,18,12,26,12,26,-3))
        text(740,759,str(R.string.home_key),26,130,ink)
    }

    private fun dialog(b: Leaderboard) {
        val error = b.state == Stage.ERROR
        val offer = b.state == Stage.OFFER
        if (!error) c.drawColor(0xc9020613.toInt())
        box(306,233,844,366,0xff010716.toInt(),28)
        box(298,222,844,366,blue,28,cyan,3)
        val title = when {
            error && b.submission != null -> R.string.failed_send
            error -> R.string.offline_title
            offer -> R.string.offer
            else -> R.string.world
        }
        text(720,277,str(title),if (offer || error) 30 else 23,780,cyan)
        when {
            error && b.game == null -> text(720,370,str(R.string.unavailable),32,760)
            error -> {
                text(720,345,str(R.string.saved1),29,775)
                text(720,397,str(R.string.saved2),27,775)
            }
            offer -> {
                val g = b.game!!
                text(720,345,num(g.points)+" "+str(R.string.score)+"   ·   "+num(g.lines)+" "+str(R.string.lines),32,760)
                text(720,398,str(R.string.offer_question),32,770)
            }
            else -> {
                text(720,345,str(R.string.quit1),40,780)
                text(720,396,str(R.string.quit2),40,780)
            }
        }
        button(445,465,255,76,str(if (error) R.string.retry_key else R.string.yes_key),!b.right)
        button(740,465,255,76,str(if (error) R.string.home_key else R.string.no_key),b.right)
    }

    fun draw(canvas: Canvas, b: Leaderboard) {
        target = canvas
        c.save()
        c.drawColor(navy)
        val scale = minOf(c.width/1440f,c.height/810f)
        c.translate((c.width-1440*scale)/2,(c.height-810*scale)/2)
        c.scale(scale,scale)
        header()
        val edit = b.state == Stage.EDIT || b.state == Stage.CONFIRM || b.state == Stage.OFFER
        when (b.state) {
            Stage.ERROR -> dialog(b)
            Stage.SENDING, Stage.LOADING -> text(720,400,str(if (b.state==Stage.SENDING) R.string.sending else R.string.loading_board),36,900)
            else -> {
                if (b.state==Stage.LIST && b.message!=0) text(1378,60,str(b.message),22,280,cyan,Paint.Align.RIGHT)
                else text(1378,60,"TOP 10  /  ONLINE",22,260,cyan,Paint.Align.RIGHT)
                table(b,edit)
                if (edit) keyboard(b)
                home(!edit || b.entry.focus==ScoreEntry.HOME)
                if (b.state==Stage.CONFIRM || b.state==Stage.OFFER) dialog(b)
            }
        }
        c.restore()
        target = null
    }
}
