package io.github.hitenpatel.songprint

import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SignatureGeneratorTest {

    /** 4 seconds of deterministic synthetic audio: three tones with slow amplitude modulation. */
    private fun syntheticSamples(): ShortArray {
        val sr = SignatureGenerator.SAMPLE_RATE
        return ShortArray(sr * 4) { i ->
            val t = i.toDouble() / sr
            val am = 0.6 + 0.4 * sin(2.0 * PI * 1.5 * t)
            val v = am * (8000 * sin(2.0 * PI * 440.0 * t) +
                4000 * sin(2.0 * PI * 1000.0 * t) +
                2000 * sin(2.0 * PI * 3000.0 * t))
            v.toInt().toShort()
        }
    }

    private fun intLE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    @Test
    fun `signature has the expected header structure`() {
        val sig = SignatureGenerator().generateSignature(syntheticSamples())

        assertEquals(0xcafe2580.toInt(), intLE(sig, 0), "header magic")
        assertEquals(0x94119c00.toInt(), intLE(sig, 12), "second magic")
        assertEquals(sig.size - 48, intLE(sig, 8), "content length field")
        assertEquals(0x40000000, intLE(sig, 48), "content header magic")
        assertTrue(sig.size > 56, "signature should contain peak content")
    }

    @Test
    fun `embedded CRC32 covers bytes 8 to end`() {
        val sig = SignatureGenerator().generateSignature(syntheticSamples())
        val expected = crc32(sig, 8, sig.size - 8)
        assertEquals(expected.toInt(), intLE(sig, 4))
    }

    @Test
    fun `signature contains peaks in at least one band`() {
        val sig = SignatureGenerator().generateSignature(syntheticSamples())
        // First band marker should appear at offset 56 (0x60030040..0x60030043)
        val marker = intLE(sig, 56)
        assertTrue(marker in 0x60030040..0x60030043, "expected band marker, got 0x${marker.toString(16)}")
    }

    @Test
    fun `generation is deterministic and generator is reusable`() {
        val gen = SignatureGenerator()
        val a = gen.generateSignature(syntheticSamples())
        val b = gen.generateSignature(syntheticSamples())
        val c = SignatureGenerator().generateSignature(syntheticSamples())
        assertTrue(a.contentEquals(b), "same generator, same input")
        assertTrue(a.contentEquals(c), "fresh generator, same input")
    }

    @Test
    fun `golden vector - synthetic input produces known signature`() {
        val sig = SignatureGenerator().generateSignature(syntheticSamples())
        val sha = MessageDigest.getInstance("SHA-256").digest(sig)
            .joinToString("") { "%02x".format(it) }
        assertEquals(GOLDEN_SHA256, sha, "signature bytes changed — algorithm regression? size=${sig.size}")
    }

    companion object {
        // SHA-256 of the signature for syntheticSamples(), captured from the
        // reference implementation. Any change here is an algorithm change.
        const val GOLDEN_SHA256 = "3ddf80a70d2e19cc557f007c17534d5fb3fd2997af77ddf9282dfbe43e8f4a67"
    }
}
