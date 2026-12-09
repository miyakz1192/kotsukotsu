package com.kotsukotsu.core.api

/** API 呼び出しの結果。通信不可・タイムアウトは NetworkError（docs/06 1.5）。 */
sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T, val status: Int) : ApiResult<T>
    data class HttpError(val status: Int, val code: String?, val message: String?) : ApiResult<Nothing>
    data class NetworkError(val cause: Throwable) : ApiResult<Nothing>
}

/** ゲームが使うAPI。テストではフェイクに差し替える。 */
interface GameApiPort {
    suspend fun children(): ApiResult<ChildrenResponse>
    suspend fun register(req: RegistrationRequest): ApiResult<RegistrationResponse>
    suspend fun settings(): ApiResult<com.kotsukotsu.core.points.PointRules>
    suspend fun summary(): ApiResult<Summary>
    suspend fun postPlay(req: PlaySessionRequest): ApiResult<PlaySessionResponse>
    suspend fun notificationSettings(): ApiResult<com.kotsukotsu.core.notify.NotifySettings>
    /** 見た目（テーマ・相棒）と褒め言葉（docs/06 1.8・1.9） */
    suspend fun appearance(): ApiResult<com.kotsukotsu.core.appearance.Appearance>
    /** 本人が描いた相棒の絵（アップロードされたままの PNG／JPEG） */
    suspend fun drawing(): ApiResult<ByteArray>
    /** 苦手な問題と、チャレンジに混ぜる数（docs/06 1.3） */
    suspend fun practice(): ApiResult<com.kotsukotsu.core.practice.Practice>
}
