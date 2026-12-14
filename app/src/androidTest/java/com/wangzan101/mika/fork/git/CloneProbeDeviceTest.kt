package com.wangzan101.mika.fork.git

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.wangzan101.mika.cap.sandbox.WorkspaceKey
import com.wangzan101.mika.fork.coding.DeviceFolders
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * FORK(coding): device probe for the clone path — the same [AndroidGit.clone] the Code tab and the
 * Git panel call. A phone workspace folder holds the marker file and lives on shared storage, so
 * this covers both reasons a first clone can fail.
 *
 * Run: `adb shell am instrument -w -e class com.wangzan101.mika.fork.git.CloneProbeDeviceTest \
 *        com.wangzan101.mika.forkdev.test/androidx.test.runner.AndroidJUnitRunner`
 */
@RunWith(AndroidJUnit4::class)
class CloneProbeDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo = "https://github.com/octocat/Hello-World.git"

    @Test
    fun cloneIntoPhoneWorkspaceFolder() = runBlocking<Unit> {
        val expected = File(DeviceFolders.base(), "clone-probe-shared")
        expected.deleteRecursively()
        val folder = DeviceFolders.create("clone-probe-shared")
        Log.i(TAG, "folder=${folder.path} marker=${File(folder, DeviceFolders.MARKER).exists()}")
        val id = "clone-probe-shared"
        DeviceFolders.remember(id, folder.path)
        val git = AndroidGit(context)
        val run = git.clone(WorkspaceKey.Project(id).wire, repo, null) { line -> Log.i(TAG, "log: $line") }
        Log.i(TAG, "clone: ok=${run.ok} exit=${run.exit} note=${run.note}\n${run.output}")
        val status = git.status(WorkspaceKey.Project(id).wire).first
        Log.i(TAG, "status: branch=${status.branch} dirty=${status.dirty} files=${folder.list()?.toList()}")
        assertTrue("clone failed: ${run.note} ${run.output}", run.ok)
        assertTrue("no README in ${folder.path}", File(folder, "README").exists())
        assertTrue("marker was not put back", File(folder, DeviceFolders.MARKER).isFile)
        assertTrue("no branch", status.branch.isNotBlank())
        assertTrue("the marker shows as a change", !status.dirty)
    }

    @Test
    fun cloneIntoAppSandboxFolder() = runBlocking<Unit> {
        val id = "clone-probe-sandbox"
        DeviceFolders.forget(id)
        File(context.filesDir, "sandbox/work/p-$id").deleteRecursively()
        val git = AndroidGit(context)
        val run = git.clone(WorkspaceKey.Project(id).wire, repo, null) { line -> Log.i(TAG, "log: $line") }
        Log.i(TAG, "sandbox clone: ok=${run.ok} exit=${run.exit} note=${run.note}\n${run.output}")
        val folder = File(context.filesDir, "sandbox/work/p-$id")
        assertTrue("clone failed: ${run.note} ${run.output}", run.ok)
        assertTrue("no README in ${folder.path}", File(folder, "README").exists())
    }

    private companion object {
        const val TAG = "CloneProbe"
    }
}
