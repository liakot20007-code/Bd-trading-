package com.example

import com.example.data.AuthValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {

    @Test
    fun validateEmail_acceptsValidAndRejectsInvalid() {
        assertNull(AuthValidator.validateEmail("trader@example.com"))
        assertNull(AuthValidator.validateEmail("  user.name+1@domain.co  "))
        assertNotNull(AuthValidator.validateEmail(""))
        assertNotNull(AuthValidator.validateEmail("invalid-email"))
        assertNotNull(AuthValidator.validateEmail("user@domain"))
    }

    @Test
    fun validateLoginPassword_enforcesMinimumLength() {
        assertNull(AuthValidator.validateLoginPassword("secret123"))
        assertNotNull(AuthValidator.validateLoginPassword(""))
        assertNotNull(AuthValidator.validateLoginPassword("12345"))
    }

    @Test
    fun validateRegistration_enforcesNameEmailPasswordAndMatch() {
        assertNull(
            AuthValidator.validateRegistration(
                fullName = "Rahim Uddin",
                email = "rahim@example.com",
                password = "Password1",
                confirmPassword = "Password1"
            )
        )
        assertNotNull(
            AuthValidator.validateRegistration("A", "rahim@example.com", "Password1", "Password1")
        )
        assertNotNull(
            AuthValidator.validateRegistration("Rahim", "bad-email", "Password1", "Password1")
        )
        assertNotNull(
            AuthValidator.validateRegistration("Rahim", "rahim@example.com", "short1", "short1")
        )
        assertNotNull(
            AuthValidator.validateRegistration("Rahim", "rahim@example.com", "OnlyLetters", "OnlyLetters")
        )
        assertNotNull(
            AuthValidator.validateRegistration("Rahim", "rahim@example.com", "12345678", "12345678")
        )
        assertNotNull(
            AuthValidator.validateRegistration("Rahim", "rahim@example.com", "Password1", "Password2")
        )
    }
}
