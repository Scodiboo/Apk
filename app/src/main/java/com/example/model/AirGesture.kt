package com.example.model

enum class AirGestureType(
    val displayName: String,
    val description: String,
    val defaultAction: SystemTouchAction
) {
    WAVE_UP(
        displayName = "Air Wave Up",
        description = "Flick hand upward in front of the lens",
        defaultAction = SystemTouchAction.SCROLL_DOWN
    ),
    WAVE_DOWN(
        displayName = "Air Wave Down",
        description = "Flick hand downward in front of the lens",
        defaultAction = SystemTouchAction.SCROLL_UP
    ),
    WAVE_LEFT(
        displayName = "Air Wave Left",
        description = "Sweep hand smoothly to the left",
        defaultAction = SystemTouchAction.GLOBAL_BACK
    ),
    WAVE_RIGHT(
        displayName = "Air Wave Right",
        description = "Sweep hand smoothly to the right",
        defaultAction = SystemTouchAction.GLOBAL_RECENTS
    ),
    DWELL_HOLD(
        displayName = "Hover Dwell",
        description = "Hold pointer steady over a target button",
        defaultAction = SystemTouchAction.TAP_AT_CURSOR
    ),
    AIR_PUSH(
        displayName = "Air Push Tap",
        description = "Quickly push open palm closer toward camera",
        defaultAction = SystemTouchAction.TAP_AT_CURSOR
    ),
    DOUBLE_WAVE(
        displayName = "Double Wave",
        description = "Quick back-and-forth side wave",
        defaultAction = SystemTouchAction.GLOBAL_HOME
    )
}

enum class SystemTouchAction(
    val displayName: String,
    val shortBadge: String,
    val category: ActionCategory
) {
    SCROLL_DOWN("Scroll Down", "SCROLL ↓", ActionCategory.SCROLL),
    SCROLL_UP("Scroll Up", "SCROLL ↑", ActionCategory.SCROLL),
    SCROLL_LEFT("Swipe Left", "SWIPE ←", ActionCategory.SCROLL),
    SCROLL_RIGHT("Swipe Right", "SWIPE →", ActionCategory.SCROLL),
    TAP_AT_CURSOR("Tap / Press Pointer", "TAP ◉", ActionCategory.TOUCH),
    GLOBAL_BACK("System Back", "BACK ◁", ActionCategory.NAV),
    GLOBAL_HOME("Home Screen", "HOME ⌂", ActionCategory.NAV),
    GLOBAL_RECENTS("Recent Apps", "RECENTS ▢", ActionCategory.NAV),
    DISABLED("Disabled", "OFF", ActionCategory.NONE)
}

enum class ActionCategory {
    SCROLL, TOUCH, NAV, NONE
}

data class AirSettings(
    val sensitivity: Float = 1.0f,
    val scrollStrength: Float = 1.0f,
    val dwellEnabled: Boolean = true,
    val dwellDurationMs: Int = 900,
    val pushTapEnabled: Boolean = true,
    val cooldownMs: Int = 550,
    val showFloatingCursor: Boolean = true,
    val showHudPill: Boolean = true,
    val hapticFeedback: Boolean = true,
    val cursorSizeScale: Float = 1.0f,
    val mappings: Map<AirGestureType, SystemTouchAction> = AirGestureType.entries.associateWith { it.defaultAction }
) {
    fun actionFor(gesture: AirGestureType): SystemTouchAction =
        mappings[gesture] ?: gesture.defaultAction
}

data class AirActionEvent(
    val id: Long,
    val gesture: AirGestureType?,
    val action: SystemTouchAction,
    val timestampMs: Long,
    val isManualTest: Boolean = false
)
