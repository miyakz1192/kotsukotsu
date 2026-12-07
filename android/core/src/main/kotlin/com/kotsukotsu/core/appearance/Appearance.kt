package com.kotsukotsu.core.appearance

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GET /api/v1/players/me/appearance（docs/05、docs/06 1.8・1.9）。九九の見た目（テーマと相棒）と褒め言葉。
 * 端末に保存し、サーバに通信できないときは最後の値を使う。
 */
@Serializable
data class Appearance(
    val theme: String = THEME_STANDARD,
    val buddy: String = BUDDY_NONE,
    @SerialName("buddy_name") val buddyName: String = "",
    @SerialName("drawing_sha256") val drawingSha256: String? = null,
    val praise: List<PraiseMessage> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    companion object {
        const val THEME_STANDARD = "standard"
        const val THEME_YURUFUWA = "yurufuwa"
        const val BUDDY_NONE = "none"
        const val BUDDY_DRAWING = "drawing"
    }
}

@Serializable
data class PraiseMessage(
    @SerialName("message_id") val messageId: String,
    val kind: String, // any / streak / many_correct / graduated / day_full
    val text: String,
)
