package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Pure naming rules for the phone folder of a device workspace (no Android calls here). */
class DeviceFoldersTest {
    @Test fun plainNameIsKept() {
        assertEquals("my-app", DeviceFolders.safeName("my-app"))
    }

    @Test fun spacesBecomeDashes() {
        assertEquals("my-cool-app", DeviceFolders.safeName("  my cool  app "))
    }

    @Test fun pathCharactersAreReplaced() {
        val name = DeviceFolders.safeName("../../etc/passwd")
        assertFalse(name.contains('/'))
        assertFalse(name.contains(".."))
        assertEquals("etc-passwd", name)
    }

    @Test fun emptyNameGetsAFallback() {
        assertEquals("workspace", DeviceFolders.safeName("   "))
        assertEquals("workspace", DeviceFolders.safeName("/"))
    }

    @Test fun longNameIsCut() {
        assertTrue(DeviceFolders.safeName("a".repeat(200)).length <= DeviceFolders.MAX_NAME)
    }

    @Test fun previewShowsTheSharedFolder() {
        assertEquals("/sdcard/Mika/workspaces/demo", DeviceFolders.previewPath("demo"))
    }

    @Test fun displayPathUsesTheRememberedFolder() {
        val dir = Files.createTempDirectory("phone-demo").toFile()
        try {
            DeviceFolders.remember("p-demo", dir.path)
            assertEquals(File(dir, "test.txt").path, DeviceFolders.displayPath(null, "p-demo", "/workspace/test.txt"))
            assertEquals(dir.path, DeviceFolders.displayPath(null, "p-demo", "/workspace"))
            assertEquals("/etc/passwd", DeviceFolders.displayPath(null, "p-demo", "/etc/passwd"))
        } finally {
            DeviceFolders.forget("p-demo")
            dir.deleteRecursively()
        }
    }

    @Test fun displayPathWithoutAFolderKeepsTheSandboxPath() {
        // No context and no remembered folder: nothing to map to, so the sandbox path stays.
        assertEquals("/workspace/test.txt", DeviceFolders.displayPath(null, "p-none", "/workspace/test.txt"))
        assertEquals("/workspace/test.txt", DeviceFolders.displayPath(null, null, "/workspace/test.txt"))
    }
}
