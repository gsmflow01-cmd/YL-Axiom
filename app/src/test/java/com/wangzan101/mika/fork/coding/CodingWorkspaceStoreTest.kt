package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The Code tab keeps workspace metadata beside the project, so these cases guard the file format. */
class CodingWorkspaceStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun store(dir: java.io.File = tmp.newFolder("coding")) =
        CodingWorkspaceStore(dir) { 1_000L }

    @Test fun createSavesAndReloads() {
        val dir = tmp.newFolder("coding")
        val store = CodingWorkspaceStore(dir) { 1_000L }
        store.create("p1", "zclaw", CodingKind.DEVICE, description = "firmware", gitUrl = "https://example.com/me/zclaw.git")

        val rows = CodingWorkspaceStore(dir).workspaces.value
        assertEquals(1, rows.size)
        assertEquals("zclaw", rows[0].name)
        assertEquals(CodingKind.DEVICE, rows[0].kind)
        assertEquals("firmware", rows[0].description)
        assertEquals("https://example.com/me/zclaw.git", rows[0].gitUrl)
        assertEquals(1_000L, rows[0].createdAt)
    }

    @Test fun sameProjectUpdatesInsteadOfDuplicating() {
        val store = store()
        store.create("p1", "first", CodingKind.DEVICE)
        store.create("p1", "second", CodingKind.REMOTE, computerId = "pc")

        assertEquals(1, store.workspaces.value.size)
        assertEquals("second", store.workspaces.value[0].name)
        assertEquals(CodingKind.REMOTE, store.workspaces.value[0].kind)
        assertEquals("pc", store.workspaces.value[0].computerId)
        assertEquals("second", store.get("p1")?.name)
    }

    @Test fun deleteRemovesTheRowAndKeepsTheOthers() {
        val store = store()
        store.create("p1", "one", CodingKind.DEVICE)
        store.create("p2", "two", CodingKind.DEVICE)
        store.delete("p1")

        assertEquals(listOf("p2"), store.workspaces.value.map { it.projectId })
        assertNull(store.get("p1"))
        store.delete("missing")
        assertEquals(1, store.workspaces.value.size)
    }

    @Test fun brokenFileIsIgnoredInsteadOfCrashing() {
        val dir = tmp.newFolder("coding-bad")
        dir.resolve("coding-v1.json").writeText("{not json")
        val store = CodingWorkspaceStore(dir)
        assertTrue(store.workspaces.value.isEmpty())
        // The next write still works and leaves a readable file.
        store.create("p1", "one", CodingKind.DEVICE)
        assertEquals(1, CodingWorkspaceStore(dir).workspaces.value.size)
    }

    @Test fun nameFromGitUrlReadsBothUrlForms() {
        assertEquals("zclaw", CodingWorkspaceStore.nameFromGitUrl("https://github.com/me/zclaw.git"))
        assertEquals("zclaw", CodingWorkspaceStore.nameFromGitUrl("https://github.com/me/zclaw/"))
        assertEquals("zclaw", CodingWorkspaceStore.nameFromGitUrl("git@github.com:me/zclaw.git"))
        assertEquals("my-repo", CodingWorkspaceStore.nameFromGitUrl("https://host/a/my repo.git"))
        assertEquals("", CodingWorkspaceStore.nameFromGitUrl(""))
    }

    @Test fun gitUrlCheckAcceptsRealUrlsAndRefusesShellInput() {
        assertTrue(CodingWorkspaceStore.isValidGitUrl("https://github.com/me/zclaw.git"))
        assertTrue(CodingWorkspaceStore.isValidGitUrl("git@github.com:me/zclaw.git"))
        assertTrue(CodingWorkspaceStore.isValidGitUrl("ssh://git@host/me/zclaw.git"))
        assertFalse(CodingWorkspaceStore.isValidGitUrl(""))
        assertFalse(CodingWorkspaceStore.isValidGitUrl("zclaw"))
        assertFalse(CodingWorkspaceStore.isValidGitUrl("https://github.com/me/zclaw.git; rm -rf /"))
        assertFalse(CodingWorkspaceStore.isValidGitUrl("https://github.com/me/`whoami`.git"))
    }
}
