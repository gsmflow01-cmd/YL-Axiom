package com.wangzan101.mika.fork.ui

/**
 * Visible fork brand name, shown as "YL Axiom" in the app UI.
 *
 * Only the display name is renamed here. Package ids, class names, preference keys, storage
 * folders ("Mika"), resource keys, tool names and prompts stay "Mika" so existing installs,
 * stored data and upstream rebases keep working. Remaining visible "Mika" strings and the
 * full internal rename are noted in `.memory/` for a later branch.
 */
object ForkBrand {
    const val NAME = "YL Axiom"
}
