package com.wangzan101.mika.fork.coding

/**
 * A coding workspace is either the phone's local sandbox workspace (a project id) or a named
 * workspace on a paired computer.
 */
sealed interface CodingWorkspace {
    val label: String

    data class Local(val projectId: String?, override val label: String) : CodingWorkspace
    data class Remote(val computerId: String, val name: String, override val label: String) : CodingWorkspace
}