package io.github.hitenpatel.songprint

import kotlin.test.Test
import kotlin.test.assertEquals

class Crc32Test {

    @Test
    fun `matches the standard CRC32 check value`() {
        // "123456789" -> 0xCBF43926 is the canonical CRC-32/ISO-HDLC check value
        val data = "123456789".encodeToByteArray()
        assertEquals(0xCBF43926L, crc32(data, 0, data.size))
    }

    @Test
    fun `respects offset and length`() {
        val data = byteArrayOf(0, 0) + "123456789".encodeToByteArray() + byteArrayOf(0)
        assertEquals(0xCBF43926L, crc32(data, 2, 9))
    }
}
