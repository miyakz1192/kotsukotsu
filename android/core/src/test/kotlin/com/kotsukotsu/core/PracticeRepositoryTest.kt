package com.kotsukotsu.core

import com.kotsukotsu.core.api.ApiResult
import com.kotsukotsu.core.practice.Practice
import com.kotsukotsu.core.practice.WeakQ
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 苦手な問題とチャレンジに混ぜる数の受け取り（docs/06 1.3）。 */
class PracticeRepositoryTest {
    private var now = 1_764_547_200_000L
    private val server = FakeServer { now }
    private val prefs = MemoryPrefs()
    private val repo = GameRepository(prefs, MemoryStore(), { server }, { now }, { "play-1" })

    @Test fun defaultsThenSyncThenKeepsLastValueOffline() = runTest {
        assertTrue(repo.register("http://server/", server.children[0], "kuku-challenge") is ApiResult.Ok)
        assertEquals(2, repo.practice.weakMix) // まだ受け取っていなければ既定の2題・苦手なし
        assertTrue(repo.practice.weak.isEmpty())
        server.practiceValue = Practice(weakMix = 4, weak = listOf(WeakQ(7, 8), WeakQ(6, 7)))
        repo.syncAll()
        assertEquals(4, repo.practice.weakMix)
        assertEquals(listOf(WeakQ(7, 8), WeakQ(6, 7)), repo.practice.weak)
        server.mode = FakeServer.Mode.OFFLINE
        server.practiceValue = Practice()
        repo.syncAll()
        assertEquals(4, repo.practice.weakMix) // 前回の値のまま
        assertEquals(2, repo.practice.weak.size)
    }

    @Test fun decodesServerJson() {
        val p = com.kotsukotsu.core.api.ApiJson.decodeFromString(Practice.serializer(),
            """{"weak_mix":3,"weak":[{"a":9,"b":7}],"settings_updated_at":null}""")
        assertEquals(Practice(3, listOf(WeakQ(9, 7)), null), p)
    }
}
