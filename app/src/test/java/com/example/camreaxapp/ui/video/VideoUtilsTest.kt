package com.example.camreaxapp.ui.video

import org.junit.Assert
import org.junit.Test

class VideoUtilsTest {

    @Test
    fun `formatDuration handles zero correctly`() {
        Assert.assertEquals("00:00", formatDuration(0))
    }

    @Test
    fun `formatDuration handles seconds correctly`() {
        Assert.assertEquals("00:05", formatDuration(5000))
        Assert.assertEquals("00:59", formatDuration(59000))
    }

    @Test
    fun `formatDuration handles minutes correctly`() {
        Assert.assertEquals("01:00", formatDuration(60000))
        Assert.assertEquals("01:05", formatDuration(65000))
        Assert.assertEquals("10:00", formatDuration(600000))
    }
}