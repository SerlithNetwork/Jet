package net.serlith.jet.util

import java.nio.ByteBuffer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SampleFramesTest {

    private val max = 64 * 1024 * 1024

    private val samples = listOf(
        "first".toByteArray(),
        ByteArray(0),
        Random(42).nextBytes(3 * 1024 * 1024),
        byteArrayOf(0, 0, 0, 1),
        "last".toByteArray(),
    )

    private fun decode(encoded: ByteArray, chunkSizes: Sequence<Int>, maxFrameSize: Int = this.max): List<ByteArray> {
        val decoder = SampleFrameDecoder(maxFrameSize)
        val frames = mutableListOf<ByteArray>()
        var position = 0
        val sizes = chunkSizes.iterator()
        while (position < encoded.size) {
            val size = minOf(sizes.next(), encoded.size - position)
            frames += decoder.feed(ByteBuffer.wrap(encoded, position, size))
            position += size
        }
        decoder.finish()
        return frames
    }

    private fun assertSamples(expected: List<ByteArray>, actual: List<ByteArray>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertContentEquals(e, a) }
    }

    @Test
    fun `encoding is a big-endian length followed by the bytes`() {
        val encoded = SampleFrameEncoder.encode(listOf(byteArrayOf(7, 8, 9), ByteArray(0)))
        assertContentEquals(byteArrayOf(0, 0, 0, 3, 7, 8, 9, 0, 0, 0, 0), encoded)
    }

    @Test
    fun `round trip in a single buffer`() {
        val encoded = SampleFrameEncoder.encode(this.samples)
        this.assertSamples(this.samples, this.decode(encoded, generateSequence { Int.MAX_VALUE }))
    }

    @Test
    fun `round trip one byte at a time`() {
        val small = this.samples.filter { it.size < 1024 } + listOf(Random(1).nextBytes(10_000))
        val encoded = SampleFrameEncoder.encode(small)
        this.assertSamples(small, this.decode(encoded, generateSequence { 1 }))
    }

    @Test
    fun `round trip with buffers splitting the length prefix and the payload`() {
        val encoded = SampleFrameEncoder.encode(this.samples)
        for (sizes in listOf(listOf(2, 3), listOf(1, 2, 3, 5, 7), listOf(3, 8191), listOf(4096, 6, 1))) {
            val cycle = generateSequence(0) { (it + 1) % sizes.size }.map { sizes[it] }
            this.assertSamples(this.samples, this.decode(encoded, cycle))
        }
    }

    @Test
    fun `split inside the length prefix keeps the state`() {
        val decoder = SampleFrameDecoder(this.max)
        val encoded = SampleFrameEncoder.encode(listOf("abc".toByteArray()))
        assertTrue(decoder.feed(ByteBuffer.wrap(encoded, 0, 2)).isEmpty())
        assertTrue(decoder.feed(ByteBuffer.wrap(encoded, 2, 3)).isEmpty())
        val frames = decoder.feed(ByteBuffer.wrap(encoded, 5, 2))
        this.assertSamples(listOf("abc".toByteArray()), frames)
        decoder.finish()
    }

    @Test
    fun `empty input yields no frames`() {
        assertEquals(0, SampleFrameEncoder.encode(emptyList()).size)
        val decoder = SampleFrameDecoder(this.max)
        assertTrue(decoder.feed(ByteBuffer.allocate(0)).isEmpty())
        decoder.finish()
    }

    @Test
    fun `truncated payload fails on finish`() {
        val encoded = SampleFrameEncoder.encode(listOf("abc".toByteArray(), "defgh".toByteArray()))
        val decoder = SampleFrameDecoder(this.max)
        val frames = decoder.feed(ByteBuffer.wrap(encoded, 0, encoded.size - 1))
        this.assertSamples(listOf("abc".toByteArray()), frames)
        assertFailsWith<SampleFrameException> { decoder.finish() }
    }

    @Test
    fun `truncated length prefix fails on finish`() {
        val encoded = SampleFrameEncoder.encode(listOf("abc".toByteArray()))
        val decoder = SampleFrameDecoder(this.max)
        decoder.feed(ByteBuffer.wrap(encoded + byteArrayOf(0, 0)))
        assertFailsWith<SampleFrameException> { decoder.finish() }
    }

    @Test
    fun `oversized length fails`() {
        val decoder = SampleFrameDecoder(1024)
        val encoded = SampleFrameEncoder.encode(listOf(ByteArray(1025)))
        assertFailsWith<SampleFrameException> { decoder.feed(ByteBuffer.wrap(encoded, 0, 4)) }
    }

    @Test
    fun `length at the bound is accepted`() {
        val sample = listOf(ByteArray(1024) { 1 })
        this.assertSamples(sample, this.decode(SampleFrameEncoder.encode(sample), generateSequence { 100 }, 1024))
    }

    @Test
    fun `negative length fails`() {
        val decoder = SampleFrameDecoder(this.max)
        assertFailsWith<SampleFrameException> {
            decoder.feed(ByteBuffer.wrap(byteArrayOf(0x80.toByte(), 0, 0, 0)))
        }
        assertFailsWith<SampleFrameException> {
            SampleFrameDecoder(this.max).feed(ByteBuffer.wrap(byteArrayOf(-1, -1, -1, -1, 1, 2)))
        }
    }

}
