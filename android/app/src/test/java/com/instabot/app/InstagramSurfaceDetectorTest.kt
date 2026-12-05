package com.instabot.app

import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.service.detector.InstagramSurfaceDetector
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class InstagramSurfaceDetectorTest {

    private lateinit var detector: InstagramSurfaceDetector

    @Before
    fun setup() {
        detector = InstagramSurfaceDetector()
    }

    @Test
    fun testNullRootNodeReturnsUnknownWithLowConfidence() {
        val result = detector.analyzeEvent(null, 0)
        assertEquals(InstagramSurface.UNKNOWN, result.surface)
        assertFalse(result.isNewReelTransition)
        assertEquals("LOW", result.confidence)
        assertNull(result.signature)
    }

    @Test
    fun testResetSessionClearsState() {
        detector.resetSession()
        val result = detector.analyzeEvent(null, 0)
        assertEquals(InstagramSurface.UNKNOWN, result.surface)
    }
}
