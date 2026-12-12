package com.mediaflow.downloader

import com.mediaflow.downloader.util.audio.*
import org.junit.Assert.*
import org.junit.Test

class AudioToolsTest {

    @Test
    fun testSupportedAudioFormats() {
        assertEquals("mp3", SupportedAudioFormat.MP3.extension)
        assertEquals("audio/mpeg", SupportedAudioFormat.MP3.mimeType)
        assertEquals("libmp3lame", SupportedAudioFormat.MP3.ffmpegCodec)

        assertEquals("wav", SupportedAudioFormat.WAV.extension)
        assertEquals("audio/wav", SupportedAudioFormat.WAV.mimeType)
        assertEquals("pcm_s16le", SupportedAudioFormat.WAV.ffmpegCodec)

        assertEquals("flac", SupportedAudioFormat.FLAC.extension)
        assertEquals("audio/flac", SupportedAudioFormat.FLAC.mimeType)

        assertEquals("opus", SupportedAudioFormat.OPUS.extension)
        assertEquals("audio/opus", SupportedAudioFormat.OPUS.mimeType)
        assertFalse(SupportedAudioFormat.OPUS.isSupported)
        assertFalse(SupportedAudioFormat.OGG.isSupported)
        assertTrue(SupportedAudioFormat.MP3.isSupported)
        assertTrue(SupportedAudioFormat.M4A.isSupported)

        assertEquals("amr", SupportedAudioFormat.AMR.extension)
        assertEquals("audio/amr", SupportedAudioFormat.AMR.mimeType)
        assertTrue(SupportedAudioFormat.AMR.isSupported)
    }

    @Test
    fun testCompressionPresetsBitrateHierarchy() {
        assertTrue(AudioCompressionPreset.LOW.targetBitrateKbps > AudioCompressionPreset.BALANCED.targetBitrateKbps)
        assertTrue(AudioCompressionPreset.BALANCED.targetBitrateKbps > AudioCompressionPreset.HIGH.targetBitrateKbps)
        assertTrue(AudioCompressionPreset.HIGH.targetBitrateKbps > AudioCompressionPreset.VOICE.targetBitrateKbps)
        assertTrue(AudioCompressionPreset.entries.all { it.format.isSupported })
    }

    @Test
    fun testEqualizerPresets() {
        assertEquals(0f, EqualizerPreset.FLAT.bassGain, 0.01f)
        assertEquals(0f, EqualizerPreset.FLAT.trebleGain, 0.01f)

        assertTrue(EqualizerPreset.BASS_BOOST.bassGain > 0f)
        assertTrue(EqualizerPreset.TREBLE_BOOST.trebleGain > 0f)
        assertTrue(EqualizerPreset.ROCK.bassGain > 0f && EqualizerPreset.ROCK.trebleGain > 0f)
    }

    @Test
    fun testAudioVolumeStats() {
        val stats = AudioVolumeStats(
            meanVolumeDb = -22.5f,
            maxVolumeDb = -1.5f,
            dynamicRangeDb = 21.0f
        )
        assertEquals(-22.5f, stats.meanVolumeDb, 0.01f)
        assertEquals(-1.5f, stats.maxVolumeDb, 0.01f)
        assertEquals(21.0f, stats.dynamicRangeDb, 0.01f)
    }
}

