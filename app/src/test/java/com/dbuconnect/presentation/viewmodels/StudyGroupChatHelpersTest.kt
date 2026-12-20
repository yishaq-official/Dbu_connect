package com.dbuconnect.presentation.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyGroupChatHelpersTest {

    @Test
    fun `findActiveMentionQuery detects trailing at tokens only`() {
        assertEquals("", findActiveMentionQuery("@"))
        assertEquals("ab", findActiveMentionQuery("Hey @ab"))
        assertEquals("hanna_t", findActiveMentionQuery("@hanna_t"))
        assertNull(findActiveMentionQuery("hello world"))
        assertNull(findActiveMentionQuery("email@dbu.edu.et"))
        assertNull(findActiveMentionQuery("@hanna done typing"))
    }

    @Test
    fun `applyMentionSuggestion replaces partial token and appends trailing space`() {
        assertEquals("@hanna_t ", applyMentionSuggestion("@ha", "hanna_t"))
        assertEquals("Hey @abebe_cs ", applyMentionSuggestion("Hey @ab", "abebe_cs"))
        assertEquals("Check this @dani_m ", applyMentionSuggestion("Check this @", "dani_m"))
    }
}
