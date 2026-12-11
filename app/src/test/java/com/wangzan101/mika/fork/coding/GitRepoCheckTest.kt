package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitRepoCheckTest {
    @Test
    fun buildsDiscoveryUrlForHttps() {
        val url = GitRepoCheck.discoveryUrl("https://github.com/me/repo.git")
        assertEquals("https://github.com/me/repo.git/info/refs?service=git-upload-pack", url.toString())
    }

    @Test
    fun buildsPageUrlWithoutGitSuffix() {
        assertEquals("https://github.com/me/repo", GitRepoCheck.pageUrl("https://github.com/me/repo.git")?.toString())
    }

    @Test
    fun dropsTrailingSlash() {
        val url = GitRepoCheck.discoveryUrl("https://github.com/me/repo/")
        assertEquals("https://github.com/me/repo/info/refs?service=git-upload-pack", url.toString())
    }

    @Test
    fun skipsSshAndGitProtocol() {
        assertNull(GitRepoCheck.discoveryUrl("git@github.com:me/repo.git"))
        assertNull(GitRepoCheck.discoveryUrl("git://example.com/me/repo.git"))
        assertNull(GitRepoCheck.pageUrl("git@github.com:me/repo.git"))
    }
}
