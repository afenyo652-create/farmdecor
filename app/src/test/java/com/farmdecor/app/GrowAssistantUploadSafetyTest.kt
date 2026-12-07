package com.farmdecor.app

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GrowAssistantUploadSafetyTest {
    @Test
    fun readsPhotoWithinConfiguredLimit() {
        val expected = ByteArray(128) { it.toByte() }
        val actual = readBoundedGrowPhoto(ByteArrayInputStream(expected), maxBytes = 128)
        assertArrayEquals(expected, actual)
    }

    @Test
    fun rejectsPhotoThatExceedsConfiguredLimit() {
        val input = ByteArrayInputStream(ByteArray(129) { it.toByte() })
        assertThrows(IllegalArgumentException::class.java) {
            readBoundedGrowPhoto(input, maxBytes = 128)
        }
    }

    @Test
    fun rejectsEmptyPhotoStream() {
        assertThrows(IllegalArgumentException::class.java) {
            readBoundedGrowPhoto(ByteArrayInputStream(ByteArray(0)), maxBytes = 128)
        }
    }
}
