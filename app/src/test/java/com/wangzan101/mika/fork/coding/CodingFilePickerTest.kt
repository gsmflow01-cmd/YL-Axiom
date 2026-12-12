package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The pure parts of the "Add files" copy: the name it picks and how it stays out of the way. */
class CodingFilePickerTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun safeFileDropsTheFolderPartAndUnsafeCharacters() {
        assertEquals("app.ts", CodingFilePicker.safeFile("content://x/src/app.ts"))
        assertEquals("my-file-.txt", CodingFilePicker.safeFile("my:file*.txt"))
        assertEquals("file", CodingFilePicker.safeFile("   "))
        assertEquals(".hidden", CodingFilePicker.safeFile(".hidden"))
    }

    @Test
    fun safeFileKeepsDotsAndSpaces() {
        assertEquals("2026 plan.md", CodingFilePicker.safeFile("2026 plan.md"))
    }

    @Test
    fun uniqueNameKeepsAFreeName() {
        val folder = tmp.newFolder("ws")
        assertEquals("app.ts", CodingFilePicker.uniqueName(folder, "app.ts"))
    }

    @Test
    fun uniqueNameDoesNotReplaceAFileTheAgentWrote() {
        val folder = tmp.newFolder("ws")
        tmp.newFile("ws/app.ts")
        assertEquals("app-2.ts", CodingFilePicker.uniqueName(folder, "app.ts"))
        tmp.newFile("ws/app-2.ts")
        assertEquals("app-3.ts", CodingFilePicker.uniqueName(folder, "app.ts"))
    }

    @Test
    fun uniqueNameHandlesNamesWithoutAnExtension() {
        val folder = tmp.newFolder("ws")
        tmp.newFile("ws/LICENSE")
        assertEquals("LICENSE-2", CodingFilePicker.uniqueName(folder, "LICENSE"))
        assertFalse(CodingFilePicker.uniqueName(folder, "LICENSE") == "LICENSE")
    }
}
