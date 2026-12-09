package com.kotsukotsu.kuku

import com.kotsukotsu.core.points.Modes
import kotlin.random.Random

data class Question(val a: Int, val b: Int) {
    val answer: Int get() = a * b
}

/** 出題（docs/06 1.3）。 */
object Quiz {
    const val PER_MODE = 9

    /**
     * @param count 出題数（ふだんは9。1日の問題数上限の残りが9未満ならその数）
     * @param weak 苦手な問題（サーバが判定した一覧、docs/06 1.3）。チャレンジのときだけ使う
     * @param weakMix チャレンジに混ぜる苦手な問題の数。苦手がそれより少なければ、ある分だけ
     */
    fun questions(mode: String, dan: Int?, count: Int = PER_MODE, random: Random = Random.Default,
                  weak: List<Question> = emptyList(), weakMix: Int = 0): List<Question> {
        val n = count.coerceIn(0, PER_MODE)
        return when (mode) {
            Modes.SEQUENTIAL -> (1..9).map { Question(dan!!, it) }.take(n) // ×1〜×9 の順
            Modes.SELECT -> (1..9).shuffled(random).map { Question(dan!!, it) }.take(n)
            Modes.CHALLENGE -> { // 81題から重複なし。苦手な問題を weakMix 題まで必ず混ぜる
                val all = (1..9).flatMap { a -> (1..9).map { b -> Question(a, b) } }
                val k = minOf(weakMix.coerceAtLeast(0), n)
                val picked = if (k == 0) emptyList()
                    else weak.distinct().filter { it.a in 1..9 && it.b in 1..9 }.shuffled(random).take(k)
                (picked + (all - picked.toSet()).shuffled(random).take(n - picked.size)).shuffled(random)
            }
            else -> error("unknown mode $mode")
        }
    }

    /** 励ましの言葉（docs/08 A5。20〜30個からランダム。文面は家庭で自由に変えてよい） */
    val ENCOURAGEMENTS = listOf(
        "きょうも いっしょに がんばろう！",
        "まいにち つづけると ちからに なるよ！",
        "まちがえても だいじょうぶ。おぼえる チャンスだよ！",
        "きのうの じぶんより ちょっと つよく なろう！",
        "くくマスターへの みち、いっぽずつ！",
        "ゆっくりでも いいよ。せいかくに いこう！",
        "きょうは どの だんに ちょうせんする？",
        "がんばる きみは かっこいい！",
        "れんしゅうは うそを つかないよ！",
        "さあ、のうみそ ウォーミングアップ！",
        "こつこつが いちばん つよい！",
        "にがてな だんも、きっと とくいに なるよ！",
        "いい ちょうし！ そのまま いこう！",
        "きょうの きみも さいこうだよ！",
        "しゅうちゅう、しゅうちゅう！",
        "1もん 1もん、ていねいに！",
        "こたえが すぐ でたら すごいね！",
        "チャレンジする きもちが たいせつ！",
        "ポイントを ためて おさいふを ふやそう！",
        "つづけた ひの かずが じまんに なるよ！",
        "まちがいは せいちょうの たね！",
        "きょうも くくで あそぼう！",
        "あたまの たいそう、はじめよう！",
        "ひとつ できたら じしんに なるよ！",
        "きみなら できる！",
    )
}
