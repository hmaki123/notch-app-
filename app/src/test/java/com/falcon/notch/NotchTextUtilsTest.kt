package com.falcon.notch

import com.falcon.notch.overlay.isRtlDirectionText
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotchTextUtilsTest {

    @Test
    fun arabicStringAlwaysResolvesRtl() {
        assertTrue(isRtlDirectionText("أحمد مصطفى عبد الرحمن", fallbackIsRtl = false))
        assertTrue(isRtlDirectionText("123 رسالة جديدة", fallbackIsRtl = false))
    }

    @Test
    fun latinStringAlwaysResolvesLtr() {
        assertFalse(isRtlDirectionText("Alexander Hamilton", fallbackIsRtl = true))
        assertFalse(isRtlDirectionText("WhatsApp Update 2026", fallbackIsRtl = true))
    }

    @Test
    fun neutralSymbolsRespectFallbackDirection() {
        assertTrue(isRtlDirectionText("12345 - 67%", fallbackIsRtl = true))
        assertFalse(isRtlDirectionText("12345 - 67%", fallbackIsRtl = false))
    }
}
