package com.wangzan101.mika.chat.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerNavTest {
    private val keys = listOf("channels", "saved", "plans", "files", "browser", "mini", "calls", "memory", "teach")

    @Test
    fun firstOpenUsesDefaultOrder() {
        assertEquals(DefaultNavOrder, normalizeNavOrder(null, keys))
    }

    /** 存下的顺序里不认识的功能丢掉;后来新加的功能接在最后,也就是收在「全部功能」里。 */
    @Test
    fun savedOrderDropsUnknownAndAppendsNew() {
        val saved = listOf("channels", "calls", "gone", NAV_DIVIDER, "saved")
        assertEquals(
            listOf("channels", "calls", NAV_DIVIDER, "saved", "plans", "files", "browser", "mini", "memory", "teach"),
            normalizeNavOrder(saved, keys),
        )
    }

    /** 以前存过顺序的人:消息渠道、浏览器挪到最上面一次,其余照他排的。 */
    @Test
    fun earlierSavedOrderGetsTheNewOnesOnTopOnce() {
        val before = listOf("saved", "plans", "files", NAV_DIVIDER, "browser", "mini", "calls", "memory", "teach")
        val raised = normalizeNavOrder(before, keys)
        assertEquals(
            listOf("channels", "browser", "saved", "plans", "files", NAV_DIVIDER, "mini", "calls", "memory", "teach"),
            raised,
        )
        // 之后他把它们拖进「全部功能」,存下来就照他的
        val moved = unpinNav(unpinNav(raised, "channels"), "browser")
        assertEquals(moved, normalizeNavOrder(moved, keys))
        assertEquals(
            listOf("saved", "plans", "files", NAV_DIVIDER, "browser", "channels", "mini", "calls", "memory", "teach"),
            moved,
        )
    }

    /** 拖动:挪到哪一位就在哪一位,越过分界线就是放进或拿出侧栏。 */
    @Test
    fun movingAcrossDividerPinsAndUnpins() {
        val order = DefaultNavOrder
        val pinned = moveNav(order, "calls", 1)
        assertEquals(listOf("channels", "calls", "browser", "saved", "plans", NAV_DIVIDER, "files", "mini", "memory", "teach"), pinned)
        val unpinned = moveNav(order, "saved", order.size - 1)
        assertEquals(listOf("channels", "browser", "plans", NAV_DIVIDER, "files", "mini", "calls", "memory", "teach", "saved"), unpinned)
    }

    /** 无障碍:放到侧栏是侧栏里最后一个,移走是全部功能里第一个。 */
    @Test
    fun pinAndUnpinLandNextToDivider() {
        assertEquals(listOf("channels", "browser", "saved", "plans", "teach", NAV_DIVIDER, "files", "mini", "calls", "memory"), pinNav(DefaultNavOrder, "teach"))
        assertEquals(listOf("channels", "browser", "plans", NAV_DIVIDER, "saved", "files", "mini", "calls", "memory", "teach"), unpinNav(DefaultNavOrder, "saved"))
    }
}
