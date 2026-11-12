package com.shrivatsav.monomail.feature.inbox.components

import org.junit.Assert.*
import org.junit.Test

class BottomDockBarTest {
    @Test fun scrollCollapsesAndReverseScrollExpandsLabels() {
        NavigationBarState.expandNavLabels()
        val connection = NavigationBarState.navScrollConnection
        connection.onPreScroll(androidx.compose.ui.geometry.Offset(0f, -61f), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
        assertEquals(0f, NavigationBarState.navLabelVisibility, 0f)
        connection.onPreScroll(androidx.compose.ui.geometry.Offset(0f, 61f), androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput)
        assertEquals(1f, NavigationBarState.navLabelVisibility, 0f)
    }

    @Test fun selectionSettlesOnTarget() {
        val motion = NavigationJellyMotion(0, 4)
        motion.resize(320f, 64f)
        motion.select(2)
        repeat(600) { motion.advance(1.0 / 60) }
        assertEquals(2f, motion.frame.position, 0.001f)
        assertFalse(motion.running)
    }
    @Test fun snapClampsToAvailableTabs() {
        val motion = NavigationJellyMotion(0, 4)
        motion.snapTo(20)
        assertEquals(3f, motion.frame.position, 0.001f)
        motion.snapTo(-1)
        assertEquals(0f, motion.frame.position, 0.001f)
    }
}
