package com.meoify.music

import com.meoify.music.playback.AudioEngineController
import com.meoify.music.playback.OutputDeviceProfile
import com.meoify.music.playback.SoundMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioEngineControllerTest {

    @Test
    fun testInterpolateAndDownsampleBands() {
        val ten = AudioEngineController.preset10For(SoundMode.BASS_BOOST)
        assertEquals(10, ten.size)

        val thirtyOne = AudioEngineController.interpolateTo31(ten)
        assertEquals(31, thirtyOne.size)
        assertEquals(ten.first(), thirtyOne.first(), 0.01f)
        assertEquals(ten.last(), thirtyOne.last(), 0.01f)

        val backToTen = AudioEngineController.downsampleTo10(thirtyOne)
        assertEquals(10, backToTen.size)
        assertEquals(ten.first(), backToTen.first(), 0.5f)
    }

    @Test
    fun testAiDeviceProfilesAndSpectrumSampling() {
        val phone = AudioEngineController.computeAiBands10(OutputDeviceProfile.PHONE_SPEAKER)
        val overEar = AudioEngineController.computeAiBands10(OutputDeviceProfile.OVER_EAR)
        assertEquals(10, phone.size)
        assertEquals(10, overEar.size)
        assertTrue(phone[0] < overEar[0])

        val spectrum = AudioEngineController.sampleSpectrum(overEar, phase = 1.2f, playing = true)
        assertEquals(28, spectrum.size)
        assertTrue(spectrum.all { it in 0f..1f })
    }
}
