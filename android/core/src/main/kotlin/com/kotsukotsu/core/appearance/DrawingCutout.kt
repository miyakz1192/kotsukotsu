package com.kotsukotsu.core.appearance

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 本人が描いた絵（紙を撮った写真）の背景を透明にして、絵のまわりで切り抜く（docs/06 1.8、テスト DrawingCutoutTest）。
 * ピクセルは ARGB の Int（Android の Bitmap.getPixels と同じ並び）。Android に依存しない純粋関数。
 *
 * 背景：写真の外周の色の中央値を「紙の色」とし、外周から紙の色に近い画素をたどって透明にする。
 * 外とつながっているかで判定するので、線で囲まれた内側の白（目や体の白）は残る。
 * 紙の色が白っぽくない（机の上など）ときは、消しすぎないよう何もしない。
 */
object DrawingCutout {
    const val MAX_SIDE = 512
    /** 紙の色との差（RGB の差の合計）がこれ以下なら背景 */
    const val TOLERANCE = 75
    /** 紙とみなす明るさ（R・G・B のいちばん小さい値） */
    const val MIN_PAPER = 150

    data class Result(val pixels: IntArray, val width: Int, val height: Int)

    /** 長い辺を maxSide に収める大きさ（小さい絵は大きくしない）。 */
    fun targetSize(w: Int, h: Int, maxSide: Int = MAX_SIDE): Pair<Int, Int> {
        val long = max(w, h)
        if (long <= maxSide) return Pair(w, h)
        return Pair(w * maxSide / long, h * maxSide / long)
    }

    /** 大きな写真を読むときの間引き（2の累乗。読んだあと長い辺が maxSide 以上になる範囲で最大）。 */
    fun sampleSize(w: Int, h: Int, maxSide: Int = MAX_SIDE): Int {
        val long = max(w, h)
        var s = 1
        while (long / (s * 2) >= maxSide) s *= 2
        return s
    }

    private fun r(c: Int) = (c shr 16) and 0xFF
    private fun g(c: Int) = (c shr 8) and 0xFF
    private fun b(c: Int) = c and 0xFF

    private fun median(values: IntArray): Int { values.sort(); return values[values.size / 2] }

    fun cutout(px: IntArray, w: Int, h: Int): IntArray {
        val out = px.copyOf()
        if (w <= 0 || h <= 0) return out
        val border = buildList {
            for (x in 0 until w) { add(px[x]); add(px[(h - 1) * w + x]) }
            for (y in 0 until h) { add(px[y * w]); add(px[y * w + w - 1]) }
        }
        val br = median(border.map(::r).toIntArray())
        val bg = median(border.map(::g).toIntArray())
        val bb = median(border.map(::b).toIntArray())
        if (min(br, min(bg, bb)) < MIN_PAPER) return out
        fun isPaper(c: Int) = abs(r(c) - br) + abs(g(c) - bg) + abs(b(c) - bb) <= TOLERANCE

        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        fun push(i: Int) {
            if (!seen[i] && isPaper(px[i])) { seen[i] = true; queue[tail++] = i }
        }
        for (x in 0 until w) { push(x); push((h - 1) * w + x) }
        for (y in 0 until h) { push(y * w); push(y * w + w - 1) }
        while (head < tail) {
            val i = queue[head++]
            out[i] = 0
            val x = i % w
            val y = i / w
            if (x > 0) push(i - 1)
            if (x < w - 1) push(i + 1)
            if (y > 0) push(i - w)
            if (y < h - 1) push(i + w)
        }
        return out
    }

    /** 透明でない部分を囲む四角に、margin の余白をつけて切り抜く。何も残らなければ null。 */
    fun crop(px: IntArray, w: Int, h: Int, margin: Int): Result? {
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if (px[y * w + x] ushr 24 != 0) { x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y) }
        }
        if (x1 < 0) return null
        val cw = x1 - x0 + 1 + margin * 2
        val ch = y1 - y0 + 1 + margin * 2
        val out = IntArray(cw * ch)
        for (y in y0..y1) for (x in x0..x1) out[(y - y0 + margin) * cw + (x - x0 + margin)] = px[y * w + x]
        return Result(out, cw, ch)
    }

    /** 背景を透明にして切り抜く。絵が見つからなければ元の写真をそのまま使う。 */
    fun process(px: IntArray, w: Int, h: Int, margin: Int = max(4, max(w, h) / 40)): Result =
        crop(cutout(px, w, h), w, h, margin) ?: Result(px.copyOf(), w, h)
}
