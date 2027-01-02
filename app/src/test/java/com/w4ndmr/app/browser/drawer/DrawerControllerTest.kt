package com.w4ndmr.app.browser.drawer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawerControllerTest {

    @Test
    fun `opens the requested side`() {
        val drawer = DrawerController()
        drawer.open(DrawerTarget.START)
        assertEquals(DrawerTarget.START, drawer.target)
        assertTrue(drawer.isOpen)
        assertEquals(DrawerSide.START, drawer.side(drawer.target))
    }

    @Test
    fun `switching sides replaces the open target`() {
        val drawer = DrawerController()
        drawer.open(DrawerTarget.START)
        drawer.open(DrawerTarget.END)
        assertEquals(DrawerTarget.END, drawer.target)
        assertEquals(DrawerSide.END, drawer.side(drawer.target))
    }

    @Test
    fun `closing reports no side`() {
        val drawer = DrawerController()
        drawer.open(DrawerTarget.END)
        drawer.close()
        assertFalse(drawer.isOpen)
        assertEquals(DrawerTarget.NONE, drawer.target)
        assertEquals(null, drawer.side(drawer.target))
    }

    @Test
    fun `locked drawer ignores open requests and closes`() {
        val drawer = DrawerController()
        drawer.open(DrawerTarget.START)
        drawer.setDrawerLocked(true)
        assertFalse(drawer.isOpen)
        drawer.open(DrawerTarget.END)
        assertEquals(DrawerTarget.NONE, drawer.target)
    }

    @Test
    fun `unlocking allows opening again`() {
        val drawer = DrawerController()
        drawer.setDrawerLocked(true)
        drawer.setDrawerLocked(false)
        drawer.open(DrawerTarget.END)
        assertEquals(DrawerTarget.END, drawer.target)
    }

    @Test
    fun `tabs and bookmarks swap sides`() {
        assertEquals(DrawerSide.START, DrawerSides.tabs(swap = false))
        assertEquals(DrawerSide.END, DrawerSides.bookmarks(swap = false))
        assertEquals(DrawerSide.END, DrawerSides.tabs(swap = true))
        assertEquals(DrawerSide.START, DrawerSides.bookmarks(swap = true))
    }

    @Test
    fun `targetFor maps a side back to a target`() {
        val drawer = DrawerController()
        assertEquals(DrawerTarget.START, drawer.targetFor(DrawerSide.START))
        assertEquals(DrawerTarget.END, drawer.targetFor(DrawerSide.END))
    }
}

class BookmarksPaneStateTest {

    @Test
    fun `starts at the root`() {
        val state = BookmarksPaneState()
        assertTrue(state.atRoot)
        assertEquals("", state.folder)
    }

    @Test
    fun `opening a folder clears the query and leaves the root`() {
        val state = BookmarksPaneState()
        state.query = "kotlin"
        state.openFolder("Dev")
        assertEquals("Dev", state.folder)
        assertEquals("", state.query)
        assertFalse(state.atRoot)
    }

    @Test
    fun `navigateBack pops one level only`() {
        val state = BookmarksPaneState()
        assertFalse(state.navigateBack())
        state.openFolder("Dev")
        assertTrue(state.navigateBack())
        assertTrue(state.atRoot)
        assertFalse(state.navigateBack())
    }
}

class HostLabelTest {

    @Test
    fun `strips scheme and www prefix`() {
        assertEquals("example.com", hostLabel("https://www.example.com/a/b"))
    }

    @Test
    fun `handles blank and schemeless urls`() {
        assertEquals("New tab", hostLabel(""))
        assertEquals("about:blank", hostLabel("about:blank"))
    }
}
