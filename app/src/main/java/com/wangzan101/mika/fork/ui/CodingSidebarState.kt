package com.wangzan101.mika.fork.ui

import android.content.Context

/**
 * Which groups and workspaces of the Code tab are unfolded.
 *
 * The sidebar is a list, so its fold state is a setting, not page state: it must come back when the
 * app is closed and opened again. Two string sets in the fork's own prefs file (the same one
 * `DeviceRoot` uses): one for the groups, one for the workspaces. A workspace id that is no longer
 * in the list is simply ignored by the sidebar.
 */
object CodingSidebarState {
    private const val PREFS = "mika_fork_coding"
    private const val BLOCKS = "sidebar_blocks"
    private const val WORKSPACES = "sidebar_workspaces"

    /** Open groups; [fallback] is used until the user folds something for the first time. */
    fun blocks(context: Context, fallback: List<String>): List<String> =
        prefs(context).getStringSet(BLOCKS, null)?.toList() ?: fallback

    fun setBlocks(context: Context, open: List<String>) {
        prefs(context).edit().putStringSet(BLOCKS, open.toSet()).apply()
    }

    fun workspaces(context: Context): List<String> =
        prefs(context).getStringSet(WORKSPACES, null)?.toList().orEmpty()

    fun setWorkspaces(context: Context, open: List<String>) {
        prefs(context).edit().putStringSet(WORKSPACES, open.toSet()).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
