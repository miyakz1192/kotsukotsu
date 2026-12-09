package com.kotsukotsu.core.practice

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GET /api/v1/players/me/practice（docs/05、docs/06 1.3）。苦手な問題と、チャレンジに混ぜる数。
 * 端末に保存し、サーバに通信できないときは最後の値を使う。
 */
@Serializable
data class Practice(
    @SerialName("weak_mix") val weakMix: Int = DEFAULT_WEAK_MIX,
    val weak: List<WeakQ> = emptyList(),
    @SerialName("settings_updated_at") val settingsUpdatedAt: String? = null,
) {
    companion object {
        const val DEFAULT_WEAK_MIX = 2
    }
}

@Serializable
data class WeakQ(val a: Int, val b: Int)
