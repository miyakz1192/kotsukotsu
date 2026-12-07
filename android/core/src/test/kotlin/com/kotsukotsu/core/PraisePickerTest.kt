package com.kotsukotsu.core

import com.kotsukotsu.core.appearance.PraiseContext
import com.kotsukotsu.core.appearance.PraiseMessage
import com.kotsukotsu.core.appearance.PraisePicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 遊び終わったときの褒め言葉（docs/06 1.9、REQ-GAME-25）。 */
class PraisePickerTest {
    private val msgs = listOf(
        PraiseMessage("a1", "any", "{name}、がんばったね"), PraiseMessage("a2", "any", "{points}ポイント ゲット"),
        PraiseMessage("s1", "streak", "れんぞく {streak}にち！ {buddy}も うれしい"),
        PraiseMessage("m1", "many_correct", "{correct}もん せいかい"),
        PraiseMessage("g1", "graduated", "そつぎょう おめでとう"),
        PraiseMessage("d1", "day_full", "きょうの ぶん ぜんぶ できたね"),
    )
    private val base = PraiseContext(name = "はると", buddyName = "ねこさん", correct = 5, points = 5, streakDays = 1,
        graduated = false, dayFull = false)

    private fun ids(ctx: PraiseContext, list: List<PraiseMessage> = msgs) =
        (0 until 40).map { PraisePicker.pick(list, ctx, null, Random(it)).messageId }.toSet()

    @Test fun ordinaryDayUsesAnyOnly() {
        assertEquals(setOf("a1", "a2"), ids(base))
    }

    @Test fun streakAndManyCorrectMixWithAny() {
        // れんぞく2日以上・10問以上せいかいは「いつでも」と混ぜる（毎日同じ文ばかりにならないように）
        assertEquals(setOf("a1", "a2", "s1"), ids(base.copy(streakDays = 2)))
        assertEquals(setOf("a1", "a2", "m1"), ids(base.copy(correct = 10)))
        assertEquals(setOf("a1", "a2", "s1", "m1"), ids(base.copy(streakDays = 5, correct = 18)))
    }

    @Test fun graduatedAndDayFullComeFirst() {
        assertEquals(setOf("g1"), ids(base.copy(graduated = true, streakDays = 3, correct = 27)))
        assertEquals(setOf("d1"), ids(base.copy(dayFull = true, correct = 27)))
        assertEquals(setOf("g1", "d1"), ids(base.copy(graduated = true, dayFull = true, correct = 27)))
        // その種類の文が無ければ、ふだんの文から選ぶ
        val noStrong = msgs.filter { it.kind != "graduated" && it.kind != "day_full" }
        assertEquals(setOf("a1", "a2"), ids(base.copy(graduated = true), noStrong))
    }

    @Test fun avoidsRepeatingLastMessage() {
        repeat(20) { seed -> assertEquals("a2", PraisePicker.pick(msgs, base, "a1", Random(seed)).messageId) }
        val one = msgs.filter { it.messageId != "a2" }
        assertEquals("a1", PraisePicker.pick(one, base, "a1", Random(1)).messageId) // 候補が1つなら同じでもよい
    }

    @Test fun fallbacks() {
        assertTrue(PraisePicker.pick(emptyList(), base, null, Random(1)).text.isNotBlank()) // 文が無ければ組み込みの1文
        // 1問もやらずに「おわる」を押したときは、ポイントや正解数の文を出さない
        val idle = PraisePicker.pick(msgs, base.copy(correct = 0, points = 0), null, Random(1))
        assertEquals("builtin-rest", idle.messageId)
    }

    @Test fun renderPlaceholders() {
        val ctx = base.copy(correct = 24, points = 30, streakDays = 3)
        assertEquals("はると ねこさん 24 30 3 {unknown}",
            PraisePicker.render("{name} {buddy} {correct} {points} {streak} {unknown}", ctx))
        assertEquals("みんなも にっこり", PraisePicker.render("{buddy}も にっこり", ctx.copy(buddyName = ""))) // 相棒なし
    }
}
