package net.serlith.jet.service

import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Service
class LoginRateLimiter {

    private val logger = LoggerFactory.getLogger(this.javaClass)

    private val maxTargetFailures = 10
    private val maxAddressFailures = 30
    private val window: Duration = Duration.ofMinutes(5)
    private val maxEntries = 100_000

    private class Window(val startedAt: Long) {
        @Volatile var failures: Int = 0
    }

    private val windows = ConcurrentHashMap<String, Window>()

    private val addressPrefix = "addr:"

    fun addressKey(address: String?): String = "$addressPrefix${address ?: "unknown"}"

    fun targetKey(kind: String, target: String): String = "$kind:${target.lowercase().take(64)}"

    fun isLimited(vararg keys: String): Boolean {
        val now = System.nanoTime()
        return keys.any { key ->
            val current = this.windows[key] ?: return@any false
            val limit = if (key.startsWith(this.addressPrefix)) this.maxAddressFailures else this.maxTargetFailures
            !this.isExpired(current, now) && current.failures >= limit
        }
    }

    fun recordFailure(vararg keys: String) {
        if (this.windows.size >= this.maxEntries) {
            this.evict()
            if (this.windows.size >= this.maxEntries) {
                this.logger.warn("Login rate limiter reached {} entries, resetting it", this.maxEntries)
                this.windows.clear()
            }
        }
        val now = System.nanoTime()
        for (key in keys) {
            this.windows.compute(key) { _, current ->
                val window = if (current == null || this.isExpired(current, now)) Window(now) else current
                window.failures += 1
                window
            }
        }
    }

    fun clear(key: String) {
        this.windows.remove(key)
    }

    private fun isExpired(window: Window, now: Long): Boolean {
        return now - window.startedAt >= this.window.toNanos()
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.MINUTES)
    fun evict() {
        val now = System.nanoTime()
        this.windows.entries.removeIf { (_, window) -> this.isExpired(window, now) }
    }

}
