package com.w4ndmr.app.browser.drawer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class DrawerSide { START, END }

enum class DrawerTarget { NONE, START, END }

/** Which side hosts which pane; mirrors the reference app's "swap bookmarks and tabs" flag. */
object DrawerSides {
    fun tabs(swap: Boolean): DrawerSide = if (swap) DrawerSide.END else DrawerSide.START
    fun bookmarks(swap: Boolean): DrawerSide = if (swap) DrawerSide.START else DrawerSide.END
}

/**
 * Drawer state machine: open target, lock mode and back ordering. Kept free of Compose
 * animation state so the transitions can be unit tested.
 */
class DrawerController {

    var target by mutableStateOf(DrawerTarget.NONE)
        private set

    var locked by mutableStateOf(false)
        private set

    val isOpen: Boolean get() = target != DrawerTarget.NONE

    fun open(target: DrawerTarget) {
        if (locked || target == DrawerTarget.NONE) return
        this.target = target
    }

    fun close() {
        target = DrawerTarget.NONE
    }

    /** Locks the drawer closed, like `DrawerLayout.setDrawerLockMode(LOCK_MODE_LOCKED_CLOSED)`. */
    fun setDrawerLocked(value: Boolean) {
        locked = value
        if (value) close()
    }

    fun side(target: DrawerTarget): DrawerSide? = when (target) {
        DrawerTarget.NONE -> null
        DrawerTarget.START -> DrawerSide.START
        DrawerTarget.END -> DrawerSide.END
    }

    fun targetFor(side: DrawerSide): DrawerTarget = when (side) {
        DrawerSide.START -> DrawerTarget.START
        DrawerSide.END -> DrawerTarget.END
    }
}

/** Folder drill-down inside the bookmarks pane. */
class BookmarksPaneState {

    var folder by mutableStateOf("")
        private set

    var query by mutableStateOf("")

    val atRoot: Boolean get() = folder.isEmpty()

    fun openFolder(name: String) {
        folder = name
        query = ""
    }

    /** Pops one folder level; returns true when there was somewhere to go back to. */
    fun navigateBack(): Boolean {
        if (atRoot) return false
        folder = ""
        query = ""
        return true
    }
}
