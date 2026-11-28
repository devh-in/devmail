package `in`.devh.mail.feature.inbox.components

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
}
