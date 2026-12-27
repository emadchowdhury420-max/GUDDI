package com.example

import com.example.model.NavigationTab
import org.junit.Assert.assertEquals
import org.junit.Test

class CleanGuddiUnitTest {

    @Test
    fun `verify primary navigation tabs`() {
        val tabs = NavigationTab.entries
        assertEquals(3, tabs.size)
        assertEquals(NavigationTab.HOME, tabs[0])
        assertEquals(NavigationTab.DOWNLOADS, tabs[1])
        assertEquals(NavigationTab.MY_GUDDI, tabs[2])
    }
}
