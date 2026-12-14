package com.wangzan101.mika.fork

/**
 * Fork feature flags. Default off (dark by default): an upstream sync that breaks the fork
 * ships with these disabled instead of blocking the update.
 */
object ForkFeatures {
    /** PC bridge / workspace-coding addon. Turned on 2026-12-09 so the pairing screen is testable. */
    val pcBridge: Boolean = true

    /** Git tools, sign-in and the Git panel (plan 2026-12-12). Off until a device run proves them. */
    val git: Boolean = false
}
