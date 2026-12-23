package com.dbuconnect.presentation.screens.discover

import org.junit.Assert.assertEquals
import org.junit.Test

class StudentInitialTest {

    @Test
    fun `initial is the first letter of the trimmed name in upper case`() {
        assertEquals("S", studentInitial("Senait Hailu"))
        assertEquals("A", studentInitial("  abel tekle"))
    }

    @Test
    fun `blank name gives a question mark instead of an empty placeholder`() {
        assertEquals("?", studentInitial(""))
        assertEquals("?", studentInitial("   "))
    }
}
