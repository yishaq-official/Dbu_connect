package com.dbuconnect.presentation.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormValidationTest {

    @Test
    fun acceptsOrdinaryEmailsFromAnyProvider() {
        assertNull(EmailRules.error("name@gmail.com"))
        assertNull(EmailRules.error("  abebe.kebede@dbu.edu.et  "))
        assertNull(EmailRules.error("first+tag@outlook.co.uk"))
    }

    @Test
    fun explainsWhatIsWrongWithABadEmail() {
        assertEquals("Enter your email address", EmailRules.error("   "))
        assertEquals("Email can't contain spaces", EmailRules.error("name @gmail.com"))
        assertEquals("Email must include an @, e.g. name@gmail.com", EmailRules.error("name.gmail.com"))
        assertEquals("Enter a full email address, e.g. name@gmail.com", EmailRules.error("name@gmail"))
        assertEquals("Enter a full email address, e.g. name@gmail.com", EmailRules.error("@gmail.com"))
    }

    @Test
    fun passwordNeedsMinimumLength() {
        assertNotNull(passwordError("12345"))
        assertNull(passwordError("123456"))
    }

    @Test
    fun requiredProfileFieldsReportEachMissingField() {
        val errors = validateRequiredProfileFields(name = " ", college = "", department = "", year = 0, maxYear = 4)

        assertFalse(errors.isValid)
        assertNotNull(errors.name)
        assertNotNull(errors.college)
        assertNotNull(errors.department)
        assertEquals("Select your year (1–4)", errors.year)
    }

    @Test
    fun completeRequiredProfileFieldsAreValid() {
        val errors = validateRequiredProfileFields(
            name = "Hana",
            college = "College of Computing",
            department = "Computer Science",
            year = 4,
            maxYear = 4
        )

        assertTrue(errors.isValid)
    }

    @Test
    fun yearBeyondDepartmentDurationIsRejected() {
        val errors = validateRequiredProfileFields(
            name = "Hana",
            college = "School of Law",
            department = "Law (LLB)",
            year = 6,
            maxYear = 5
        )

        assertEquals("Select your year (1–5)", errors.year)
    }
}
