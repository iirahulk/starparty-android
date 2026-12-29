package com.starparty.app

import com.starparty.app.core.common.EmailValidator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailValidatorTest {

    @Test
    fun validatesEmailsProperly() {
        assertTrue(EmailValidator.isValid("viewer@gmail.com"))
        assertTrue(EmailValidator.isValid("  alex.stream+party@example.co.in "))

        assertFalse(EmailValidator.isValid(""))
        assertFalse(EmailValidator.isValid("missing-at.com"))
        assertFalse(EmailValidator.isValid("bad@domain"))
        assertFalse(EmailValidator.isValid("space user@gmail.com"))
    }
}
