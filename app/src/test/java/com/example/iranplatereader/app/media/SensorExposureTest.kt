package com.example.iranplatereader.app.media

import org.junit.Assert.assertTrue
import org.junit.Test

class SensorExposureTest {
    @Test fun millisecondsComeFromActualSensorAndMissingFieldsStayUnknown() {
        val measured = SensorExposure(8_250_000, 800, 1).label()
        assertTrue("8.250" in measured && "ISO 800" in measured && "AE 1" in measured)
        val unknown = SensorExposure(null, null, null).label()
        assertTrue(unknown.none { it.isDigit() })
    }
}
