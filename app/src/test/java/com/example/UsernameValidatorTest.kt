package com.example

import com.example.data.firebase.UsernameStatus
import com.example.data.firebase.UsernameValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameValidatorTest {

    @Test
    fun normalizeStripsAtAndLowercases() {
        assertEquals("nova.being_1", UsernameValidator.normalize("  @Nova.Being_1  "))
    }

    @Test
    fun validUsernameReturnsNullLocalError() {
        assertNull(UsernameValidator.validateLocally("nova.being"))
        assertNull(UsernameValidator.validateLocally("sky_2026"))
        assertNull(UsernameValidator.validateLocally("abc"))
    }

    @Test
    fun reservedHandlesAreRejected() {
        assertTrue(UsernameValidator.validateLocally("admin") is UsernameStatus.Reserved)
        assertTrue(UsernameValidator.validateLocally("BABLE") is UsernameStatus.Reserved)
        assertTrue(UsernameValidator.validateLocally("support") is UsernameStatus.Reserved)
    }

    @Test
    fun invalidFormatsAreRejected() {
        assertTrue(UsernameValidator.validateLocally("ab") is UsernameStatus.Invalid)
        assertTrue(UsernameValidator.validateLocally(".leading") is UsernameStatus.Invalid)
        assertTrue(UsernameValidator.validateLocally("trailing.") is UsernameStatus.Invalid)
        assertTrue(UsernameValidator.validateLocally("bad..dots") is UsernameStatus.Invalid)
        assertTrue(UsernameValidator.validateLocally("has space") is UsernameStatus.Invalid)
    }
}
