package com.kotsukotsu.core.appearance

import kotlin.random.Random

/** 褒め言葉の差し込みと、選び方の材料（その日の「おわる」までの結果）。 */
data class PraiseContext(
    val name: String,
    /** 相棒の呼び名。相棒なしなら空 */
    val buddyName: String,
    /** きょう（この起動で）せいかいした問題の数 */
    val correct: Int,
    /** きょう（この起動で）もらったポイント */
    val points: Int,
    val streakDays: Int,
    /** この起動で そつぎょうした段がある */
    val graduated: Boolean,
    /** きょうの上限（ポイントか問題数）まで やった */
    val dayFull: Boolean,
)

/**
 * 遊び終わったときの褒め言葉（docs/06 1.9、純粋関数、テスト PraisePickerTest）。
 * - そつぎょう・きょうの上限まで の日は、その文を優先する（特別な日なので）。
 * - れんぞく2日以上・10問以上せいかい の文は「いつでも」の文と混ぜて選ぶ（毎日同じ文ばかりにならないように）。
 * - 前回と同じ文は避ける。1問もやらずに終えたときは、数の入った文を出さない。
 */
object PraisePicker {
    const val ANY = "any"
    const val STREAK = "streak"
    const val MANY_CORRECT = "many_correct"
    const val GRADUATED = "graduated"
    const val DAY_FULL = "day_full"
    const val MANY_CORRECT_MIN = 10
    const val STREAK_MIN = 2
    private val FALLBACK = PraiseMessage("builtin", ANY, "きょうも よく がんばったね！")
    private val REST = PraiseMessage("builtin-rest", ANY, "また いっしょに あそぼうね")
    private val PLACEHOLDER = Regex("\\{([a-z_]+)\\}")

    fun pick(messages: List<PraiseMessage>, ctx: PraiseContext, lastMessageId: String?, random: Random): PraiseMessage {
        if (ctx.correct <= 0) return REST
        val strong = buildSet { if (ctx.graduated) add(GRADUATED); if (ctx.dayFull) add(DAY_FULL) }
        val mild = buildSet {
            add(ANY)
            if (ctx.streakDays >= STREAK_MIN) add(STREAK)
            if (ctx.correct >= MANY_CORRECT_MIN) add(MANY_CORRECT)
        }
        val candidates = messages.filter { it.kind in strong }.ifEmpty { messages.filter { it.kind in mild } }
        if (candidates.isEmpty()) return FALLBACK
        val fresh = candidates.filter { it.messageId != lastMessageId }.ifEmpty { candidates }
        return fresh[random.nextInt(fresh.size)]
    }

    fun render(text: String, ctx: PraiseContext): String = PLACEHOLDER.replace(text) { m ->
        when (m.groupValues[1]) {
            "name" -> ctx.name
            "buddy" -> ctx.buddyName.ifBlank { "みんな" }
            "correct" -> ctx.correct.toString()
            "points" -> ctx.points.toString()
            "streak" -> ctx.streakDays.toString()
            else -> m.value
        }
    }
}
