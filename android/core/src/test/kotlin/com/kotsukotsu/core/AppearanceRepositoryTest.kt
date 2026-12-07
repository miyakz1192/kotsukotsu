package com.kotsukotsu.core

import com.kotsukotsu.core.api.ApiResult
import com.kotsukotsu.core.appearance.Appearance
import com.kotsukotsu.core.appearance.PraiseContext
import com.kotsukotsu.core.appearance.PraiseMessage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 見た目と褒め言葉の受け取り、本人の絵の取り直し（docs/06 1.8・1.9）。 */
class AppearanceRepositoryTest {
    private var now = 1_764_547_200_000L
    private val server = FakeServer { now }
    private val prefs = MemoryPrefs()
    private val repo = GameRepository(prefs, MemoryStore(), { server }, { now }, { "play-1" })
    private val saved = mutableListOf<ByteArray>()

    private suspend fun registered() {
        assertTrue(repo.register("http://server/", server.children[0], "kuku-challenge") is ApiResult.Ok)
        repo.onDrawing = { saved += it; true }
    }

    @Test fun defaultsBeforeFirstSyncAndKeepsLastValueOffline() = runTest {
        registered()
        assertEquals(Appearance.THEME_STANDARD, repo.appearance.theme) // まだ受け取っていなければ今までの見た目
        assertEquals(Appearance.BUDDY_NONE, repo.appearance.buddy)
        server.look = Appearance(theme = Appearance.THEME_YURUFUWA, buddy = "cat", buddyName = "ねこさん",
            praise = listOf(PraiseMessage("a1", "any", "{name}、{buddy}と がんばったね")))
        repo.syncAll()
        assertEquals("cat", repo.appearance.buddy)
        server.mode = FakeServer.Mode.OFFLINE
        server.look = Appearance()
        repo.syncAll()
        assertEquals(Appearance.THEME_YURUFUWA, repo.appearance.theme) // 前回の値のまま
        val ctx = PraiseContext("はると", repo.appearance.buddyName, correct = 9, points = 9, streakDays = 1, graduated = false, dayFull = false)
        assertEquals("はると、ねこさんと がんばったね", repo.praise(ctx, Random(1)))
        assertEquals("a1", prefs.lastPraiseId)
        assertEquals(0, server.drawingRequests) // 絵を使わない設定なら取りに行かない
    }

    @Test fun drawingFetchedOnlyWhenChanged() = runTest {
        registered()
        server.drawingBytes = byteArrayOf(1, 2, 3)
        server.look = Appearance(buddy = Appearance.BUDDY_DRAWING, buddyName = "もも", drawingSha256 = "sha-1")
        assertFalse(repo.hasDrawing)
        repo.syncAll()
        assertEquals(1, server.drawingRequests)
        assertEquals(listOf<Byte>(1, 2, 3), saved.single().toList())
        assertTrue(repo.hasDrawing)
        repo.syncAll()
        assertEquals(1, server.drawingRequests) // 同じ絵は取り直さない
        server.drawingBytes = byteArrayOf(9)
        server.look = server.look.copy(drawingSha256 = "sha-2")
        repo.syncAll()
        assertEquals(2, server.drawingRequests)
        assertEquals(listOf<Byte>(9), saved.last().toList())
        assertEquals("sha-2", prefs.drawingSha)
    }

    @Test fun failedSaveRetriesNextTime() = runTest {
        registered()
        repo.onDrawing = { false } // 画像が壊れていた・保存できなかった
        server.drawingBytes = byteArrayOf(1)
        server.look = Appearance(buddy = Appearance.BUDDY_DRAWING, drawingSha256 = "sha-1")
        repo.syncAll()
        assertNull(prefs.drawingSha)
        repo.onDrawing = { true }
        repo.syncAll()
        assertEquals(2, server.drawingRequests)
        assertEquals("sha-1", prefs.drawingSha)
    }
}
