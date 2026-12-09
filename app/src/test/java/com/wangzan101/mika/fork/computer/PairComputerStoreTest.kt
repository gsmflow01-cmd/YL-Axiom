package com.wangzan101.mika.fork.computer

import com.wangzan101.mika.settings.KeyCipher
import com.wangzan101.mika.settings.McpServerStore
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The pairing entry is a normal MCP server config; these check the two things that broke on a phone. */
class PairComputerStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Reverses bytes; enough to prove the token file is not plain text. */
    private class ReverseCipher : KeyCipher {
        override fun encrypt(plain: ByteArray) = plain.reversedArray()
        override fun decrypt(data: ByteArray) = data.reversedArray()
    }

    private fun pairStore() = PairComputerStore(McpServerStore(tmp.root, ReverseCipher(), OkHttpClient()))

    @Test
    fun urlWithoutPathGetsTheMcpRoute() {
        val want = "http://192.168.1.112:8766/mcp"
        assertEquals(want, PairComputerStore.normalizeUrl("http://192.168.1.112:8766"))
        assertEquals(want, PairComputerStore.normalizeUrl("  http://192.168.1.112:8766/  "))
        assertEquals(want, PairComputerStore.normalizeUrl("http://192.168.1.112:8766/mcp"))
        assertEquals("https://example.com/sse", PairComputerStore.normalizeUrl("https://example.com/sse/"))
        assertEquals("", PairComputerStore.normalizeUrl("   "))
    }

    @Test
    fun saveKeepsTheEntryOnDiskAndASecondSaveUpdatesIt() {
        val pair = pairStore()
        val first = pair.save(pair.config(null, "PC", "http://192.168.1.112:8766", true), "s3cret").getOrThrow()
        assertEquals("http://192.168.1.112:8766/mcp", first.url)

        val plain = File(tmp.root, "mcp-servers.json")
        assertTrue("config file must exist after Save", plain.isFile)
        assertTrue(plain.readText().contains("192.168.1.112:8766/mcp"))
        assertFalse("the token must not sit in the plain config", plain.readText().contains("s3cret"))

        pair.save(pair.config(first.id, "PC renamed", "http://192.168.1.112:8766", true), "").getOrThrow()
        assertEquals("a second Save must not duplicate the row", 1, pair.store.servers.value.size)
        assertEquals("PC renamed", pair.store.servers.value.single().name)
        assertEquals("s3cret", pair.store.token(first.id))
    }

    @Test
    fun aRefusedEntryIsReportedAndNothingIsStored() {
        val pair = pairStore()
        val refused = pair.save(pair.config(null, "PC", "http://192.168.1.112:8766/mcp", false), "t")
        assertTrue("plain http without the switch must fail", refused.isFailure)
        assertTrue(pair.store.servers.value.isEmpty())
    }

    @Test
    fun removeDeletesTheEntryAndItsToken() {
        val pair = pairStore()
        val saved = pair.save(pair.config(null, "PC", "http://192.168.1.112:8766", true), "tok").getOrThrow()
        pair.remove(saved.id)
        assertTrue(pair.store.servers.value.isEmpty())
        assertEquals(null, pair.store.token(saved.id))
    }
}
