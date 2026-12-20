package com.dbuconnect.data.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UsernameAndMentionTest {

    @Test
    fun `normalizeUsername trims whitespace strips leading at and lowercases`() {
        assertEquals("abebe_cs", normalizeUsername("  @Abebe_CS  "))
        assertEquals("hanna_t", normalizeUsername("Hanna_T"))
        assertEquals("dani123", normalizeUsername("@@dani123"))
    }

    @Test
    fun `validateUsernameFormat accepts valid handles and rejects invalid ones`() {
        assertNull(validateUsernameFormat("abebe_cs"))
        assertNull(validateUsernameFormat("@hanna99"))
        assertNull(validateUsernameFormat("a12"))

        assertNotNull(validateUsernameFormat(""))
        assertNotNull(validateUsernameFormat("ab"))
        assertNotNull(validateUsernameFormat("1student"))
        assertNotNull(validateUsernameFormat("_leading"))
        assertNotNull(validateUsernameFormat("bad-handle"))
        assertNotNull(validateUsernameFormat("a".repeat(25)))
    }

    @Test
    fun `suggestUsernameFromName produces valid normalized handle`() {
        val suggested = suggestUsernameFromName("Abebe Kebede")
        assertEquals("abebe_kebede", suggested)
        assertNull(validateUsernameFormat(suggested))

        val fromEmail = suggestUsernameFromName("", "hanna.t@dbu.edu.et")
        assertEquals("hanna_t", fromEmail)
        assertNull(validateUsernameFormat(fromEmail))

        val shortFallback = suggestUsernameFromName("A")
        assertNull(validateUsernameFormat(shortFallback))
    }

    @Test
    fun `extractMentions finds unique lowercase handles in message text`() {
        val mentions = extractMentions("Hey @abebe_cs check this with @Hanna_T and @abebe_cs!")
        assertEquals(listOf("abebe_cs", "hanna_t"), mentions)
    }

    @Test
    fun `extractMentions ignores invalid short handles and plain emails`() {
        val mentions = extractMentions("Ping @ab or wait for @ok1 and @student_01")
        assertEquals(listOf("ok1", "student_01"), mentions)
    }
}
