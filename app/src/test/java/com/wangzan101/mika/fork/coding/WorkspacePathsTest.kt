package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The sandbox path to real folder rule (no Android calls here). */
class WorkspacePathsTest {
    private val root = File("/data/user/0/pkg/files/sandbox/work/p-1")

    @Test fun theRootBecomesTheFolder() {
        assertEquals(root.path, WorkspacePaths.map(root, "/workspace"))
        assertEquals(root.path, WorkspacePaths.map(root, "/workspace/"))
    }

    @Test fun aFileKeepsItsPlaceUnderTheFolder() {
        assertEquals(File(root, "README.md").path, WorkspacePaths.map(root, "/workspace/README.md"))
        assertEquals(File(root, "src/app.ts").path, WorkspacePaths.map(root, "/workspace/src/app.ts"))
    }

    @Test fun aPathOutsideTheRootIsNotChanged() {
        assertEquals("/etc/passwd", WorkspacePaths.map(root, "/etc/passwd"))
        assertEquals("/workspacex/a", WorkspacePaths.map(root, "/workspacex/a"))
    }

    @Test fun withoutAFolderTheSandboxPathStays() {
        assertEquals("/workspace/README.md", WorkspacePaths.map(null, "/workspace/README.md"))
    }
}
