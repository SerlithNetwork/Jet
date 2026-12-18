package net.serlith.jet.util

import java.nio.ByteBuffer

/**
 * Archived sample object format: each sample is a 4-byte big-endian length followed by the sample bytes.
 */
object SampleFrameEncoder {

    const val LENGTH_BYTES = 4

    fun encode(samples: List<ByteArray>): ByteArray {
        var total = 0L
        for (sample in samples) {
            total += LENGTH_BYTES + sample.size
        }
        if (total > Int.MAX_VALUE) {
            throw IllegalArgumentException("Framed samples exceed ${Int.MAX_VALUE} bytes ($total)")
        }

        val buffer = ByteBuffer.allocate(total.toInt())
        for (sample in samples) {
            buffer.putInt(sample.size)
            buffer.put(sample)
        }
        return buffer.array()
    }

}

class SampleFrameException(message: String) : RuntimeException(message)

/**
 * Incremental decoder for [SampleFrameEncoder] output. Buffers may split a frame, or its length prefix, at any byte.
 * Not thread-safe; use one instance per stream.
 */
class SampleFrameDecoder(
    private val maxFrameSize: Int,
) {

    private val header = ByteArray(SampleFrameEncoder.LENGTH_BYTES)
    private var headerPosition = 0

    private var frame: ByteArray? = null
    private var framePosition = 0

    /**
     * Consumes all remaining bytes of [buffer] and returns the frames completed by them, in order.
     */
    fun feed(buffer: ByteBuffer): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()
        while (buffer.hasRemaining()) {
            val current = this.frame
            if (current == null) {
                val count = minOf(buffer.remaining(), this.header.size - this.headerPosition)
                buffer.get(this.header, this.headerPosition, count)
                this.headerPosition += count
                if (this.headerPosition < this.header.size) {
                    continue
                }

                this.headerPosition = 0
                val length = ByteBuffer.wrap(this.header).int
                if (length < 0 || length > this.maxFrameSize) {
                    throw SampleFrameException("Invalid frame length $length (maximum ${this.maxFrameSize})")
                }
                if (length == 0) {
                    frames.add(ByteArray(0))
                    continue
                }
                this.frame = ByteArray(length)
                this.framePosition = 0
                continue
            }

            val count = minOf(buffer.remaining(), current.size - this.framePosition)
            buffer.get(current, this.framePosition, count)
            this.framePosition += count
            if (this.framePosition == current.size) {
                frames.add(current)
                this.frame = null
                this.framePosition = 0
            }
        }
        return frames
    }

    /**
     * Call once the input has ended. Fails if the input stopped inside a frame.
     */
    fun finish() {
        if (this.headerPosition != 0 || this.frame != null) {
            throw SampleFrameException("Truncated frame at end of input")
        }
    }

}
