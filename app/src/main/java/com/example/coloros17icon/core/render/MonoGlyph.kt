package com.example.coloros17icon.core.render

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Đổi logo nhiều màu thành hình một màu mà không mất chi tiết.
 *
 * Tô trắng cả logo thì nét trắng nằm trong hình đặc (vòng tròn và tam giác của YouTube Music) biến mất.
 * Ở đây logo được chia thành các mảng sáng, tối và có màu. Mảng trùng màu nền của icon vốn trông như lỗ thủng nên được khoét;
 * mảng khác loại nằm gọn trong mảng lớn hơn cũng vậy. Logo không có mảng nào như thế giữ nguyên.
 */
object MonoGlyph {

    private const val LIGHT = 1
    private const val COLOR = 2
    private const val DARK = 3
    /** Hai điểm cạnh nhau lệch quá mức này là đường ranh giới, không phải chuyển màu dần. */
    private const val EDGE = 48
    private const val SOFT_EDGE = 16
    /** Nhiều mảng hơn thế này là ảnh chụp hay tranh vẽ, khoét ra chỉ thêm rối. */
    private const val MAX_PARTS = 48

    /**
     * Trả về điểm ảnh mới với phần khoét trong suốt, hoặc null nếu logo không cần đổi.
     * [ground] là màu nền của icon, null nếu logo nằm trên nền trong suốt.
     */
    fun cut(px: IntArray, w: Int, h: Int, ground: Int? = null): IntArray? {
        val tone = IntArray(w * h) { toneOf(px[it]) }
        val solid = tone.count { it != 0 }
        if (solid < 64) return null
        return cut(px, w, h, ground, tone, solid, byTone = true)
            // Cả logo chỉ còn là một khối trơn (đĩa tròn, ô vuông): thử tách theo từng màu.
            ?: if (solid >= w * h * 0.72f) cut(px, w, h, ground, tone, solid, byTone = false) else null
    }

    private fun cut(px: IntArray, w: Int, h: Int, ground: Int?, tone: IntArray, solid: Int, byTone: Boolean): IntArray? {
        val n = w * h
        val edge = if (byTone) EDGE else SOFT_EDGE
        val queue = IntArray(n)
        var head = 0
        var tail = 0

        // Điểm ở đường ranh giới bị pha hai màu: nhận loại của mảng gần nhất.
        val blurred = BooleanArray(n) { i ->
            tone[i] != 0 && near(i, w, h) { j -> tone[j] != 0 && distance(px[i], px[j]) > edge }
        }
        val label = IntArray(n) { if (blurred[it]) 0 else tone[it] }
        if (!byTone) {
            val kind = IntArray(n)
            var kinds = 0
            for (start in 0 until n) {
                if (label[start] == 0 || kind[start] != 0) continue
                kinds++
                head = 0; tail = 0
                queue[tail++] = start; kind[start] = kinds
                while (head < tail) near(queue[head++], w, h) { j ->
                    if (kind[j] == 0 && label[j] != 0) { kind[j] = kinds; queue[tail++] = j }
                    false
                }
            }
            kind.copyInto(label)
        }
        head = 0; tail = 0
        for (i in 0 until n) if (label[i] != 0) queue[tail++] = i
        while (head < tail) {
            val i = queue[head++]
            near(i, w, h) { j -> if (blurred[j] && label[j] == 0) { label[j] = label[i]; queue[tail++] = j }; false }
        }
        for (i in 0 until n) if (tone[i] != 0 && label[i] == 0) label[i] = tone[i]

        // Các mảng liền nhau cùng loại.
        val part = IntArray(n) { -1 }
        val area = ArrayList<Int>()
        for (start in 0 until n) {
            if (label[start] == 0 || part[start] >= 0) continue
            val id = area.size
            head = 0; tail = 0
            queue[tail++] = start; part[start] = id
            while (head < tail) near(queue[head++], w, h) { j ->
                if (part[j] < 0 && label[j] == label[start]) { part[j] = id; queue[tail++] = j }
                false
            }
            area += tail
        }
        val count = area.size
        val speck = solid / 400
        val big = (0 until count).filter { area[it] > speck }
        if (big.size !in 2..MAX_PARTS) return null
        val same = IntArray(count)
        if (ground != null) for (i in 0 until n) if (part[i] >= 0 && distance(px[i], ground) <= EDGE) same[part[i]]++

        // Chu vi, phần chạm ra ngoài và đường ranh giữa từng cặp mảng.
        val rim = IntArray(count)
        val open = IntArray(count)
        val border = HashMap<Long, IntArray>()
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val a = part[i]
            if (a < 0) continue
            for (d in 0 until 4) {
                val nx = x + DX[d]; val ny = y + DY[d]
                val b = if (nx < 0 || ny < 0 || nx >= w || ny >= h) -1 else part[ny * w + nx]
                if (b == a) continue
                rim[a]++
                if (b < 0) { open[a]++; continue }
                val e = border.getOrPut(a.toLong() * count + b) { IntArray(2) }
                e[0]++
                if (blurred[i] || blurred[ny * w + nx]) e[1]++
            }
        }

        // Đi từ ngoài vào trong: mảng chạm ra ngoài là hình đặc, mảng nằm trong nó bị khoét, mảng nằm trong phần khoét lại đặc.
        val state = IntArray(count)          // 0 chưa xét, 1 đặc, 2 khoét
        for (c in big) if (same[c] >= area[c] * 0.6f) state[c] = 2 else if (open[c] >= rim[c] * 0.2f) state[c] = 1
        if (big.all { state[it] == 0 }) state[big.maxByOrNull { open[it] }!!] = 1
        var front = big.filter { state[it] != 0 }
        while (front.isNotEmpty()) {
            val next = ArrayList<IntArray>()
            for (c in big) {
                if (state[c] != 0) continue
                val parent = front.maxByOrNull { border[c.toLong() * count + it]?.get(0) ?: 0 }!!
                val e = border[c.toLong() * count + parent] ?: continue
                val detail = e[1] >= e[0] * 0.5f && (state[parent] == 2 || area[c] <= area[parent])
                next += intArrayOf(c, if (detail) 3 - state[parent] else state[parent])
            }
            next.forEach { state[it[0]] = it[1] }
            front = next.map { it[0] }
        }
        // Chấm quá nhỏ đi theo mảng chứa nó.
        val longest = IntArray(count)
        border.forEach { (key, e) ->
            val a = (key / count).toInt()
            val b = (key % count).toInt()
            if (area[a] <= speck && area[b] > speck && e[0] > longest[a]) { longest[a] = e[0]; state[a] = state[b] }
        }

        val gone = (0 until count).sumOf { if (state[it] == 2) area[it] else 0 }
        if (gone < solid * 0.012f || solid - gone < solid * 0.08f) return null
        val out = px.copyOf()
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if ((px[i] ushr 24) == 0) continue
            var hole = 0
            var all = 0
            for (yy in max(0, y - 1)..min(h - 1, y + 1)) for (xx in max(0, x - 1)..min(w - 1, x + 1)) {
                val p = part[yy * w + xx]
                if (p < 0) continue
                all++
                if (state[p] == 2) hole++
            }
            if (hole > 0) out[i] = (px[i] and 0xFFFFFF) or (((px[i] ushr 24) * (all - hole) / all) shl 24)
        }
        return out
    }

    private val DX = intArrayOf(1, -1, 0, 0)
    private val DY = intArrayOf(0, 0, 1, -1)

    private fun toneOf(c: Int): Int {
        if ((c ushr 24) < 128) return 0
        val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
        return if (min(r, min(g, b)) >= 200) LIGHT else if (max(r, max(g, b)) <= 72) DARK else COLOR
    }

    private inline fun near(i: Int, w: Int, h: Int, hit: (Int) -> Boolean): Boolean {
        val x = i % w
        val y = i / w
        return x > 0 && hit(i - 1) || x < w - 1 && hit(i + 1) || y > 0 && hit(i - w) || y < h - 1 && hit(i + w)
    }

    private fun distance(a: Int, b: Int): Int = max(
        abs((a shr 16 and 255) - (b shr 16 and 255)), max(abs((a shr 8 and 255) - (b shr 8 and 255)), abs((a and 255) - (b and 255)))
    )
}
