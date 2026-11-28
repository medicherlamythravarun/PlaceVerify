package com.example.placeverify

import com.example.placeverify.ui.safeError
import org.junit.Assert.*
import org.junit.Test

class LoadErrorTest {
    @Test fun doesNotExposeDetailsForInvalidAndUnknownErrors() {
        val invalid = safeError(IllegalArgumentException("private details"))
        val unknown = safeError(Exception("private details"))
        assertFalse(invalid.message.contains("private details"))
        assertFalse(unknown.message.contains("private details"))
        assertFalse(unknown.unauthorized)
    }
}
