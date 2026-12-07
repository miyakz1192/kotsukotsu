package com.kotsukotsu.core

import com.kotsukotsu.core.appearance.DrawingCutout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 本人の絵の背景を透明にして切り抜く（docs/06 1.8）。ピクセルは ARGB の Int。 */
class DrawingCutoutTest {
    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private val paper = rgb(226, 224, 218) // 少し灰色がかった紙
    private val line = rgb(40, 30, 30)
    private val pink = rgb(240, 150, 180)

    /** 20x20 の紙に、(5,5)〜(14,14) の黒い枠。枠の中は白、真ん中にピンクの点。 */
    private fun picture(): IntArray {
        val w = 20
        val px = IntArray(w * w) { i -> val x = i % w; val y = i / w; if ((x + y) % 7 == 0) rgb(214, 212, 206) else paper } // 紙のむら
        for (i in 5..14) { px[5 * w + i] = line; px[14 * w + i] = line; px[i * w + 5] = line; px[i * w + 14] = line }
        for (y in 6..13) for (x in 6..13) px[y * w + x] = rgb(250, 250, 250)
        px[10 * w + 10] = pink
        return px
    }

    @Test fun outsideWhiteBecomesTransparentInsideWhiteStays() {
        val out = DrawingCutout.cutout(picture(), 20, 20)
        assertEquals(0, out[0] ushr 24) // 角（紙）は透明
        assertEquals(0, out[3 * 20 + 17] ushr 24) // むらのある紙も透明
        assertEquals(0xFF, out[5 * 20 + 5] ushr 24) // 線は残る
        assertEquals(rgb(250, 250, 250), out[8 * 20 + 8]) // 枠の中の白は残る（外とつながっていない）
        assertEquals(pink, out[10 * 20 + 10])
    }

    @Test fun cropsToTheCharacterWithMargin() {
        val r = DrawingCutout.process(picture(), 20, 20, margin = 1)
        assertEquals(12, r.width) // 5..14 の10px ＋ 両側1px
        assertEquals(12, r.height)
        assertEquals(0xFF, r.pixels[1 * 12 + 1] ushr 24) // 左上の線
        assertEquals(0, r.pixels[0] ushr 24) // 余白は透明
    }

    @Test fun blankPhotoIsKeptAsIs() {
        // 絵が見つからない（全部が紙）なら、切り抜かずにそのまま使う
        val px = IntArray(16) { paper }
        val r = DrawingCutout.process(px, 4, 4)
        assertEquals(4, r.width)
        assertTrue(r.pixels.all { it ushr 24 == 0xFF })
    }

    @Test fun darkBackgroundIsNotRemoved() {
        // 背景が白っぽくない写真（机の上など）は、消しすぎないよう何もしない
        val px = IntArray(100) { rgb(90, 70, 50) }
        px[55] = pink
        val out = DrawingCutout.cutout(px, 10, 10)
        assertTrue(out.all { it ushr 24 == 0xFF })
    }

    @Test fun decodeSizes() {
        assertEquals(Pair(512, 384), DrawingCutout.targetSize(4032, 3024, 512))
        assertEquals(Pair(300, 200), DrawingCutout.targetSize(300, 200, 512)) // 小さい絵は大きくしない
        assertEquals(4, DrawingCutout.sampleSize(4032, 3024, 512)) // 1008x756 で読んでから縮める
        assertEquals(1, DrawingCutout.sampleSize(600, 400, 512))
    }
}
