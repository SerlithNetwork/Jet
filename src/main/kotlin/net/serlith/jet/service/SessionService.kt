package net.serlith.jet.service

import net.serlith.jet.util.SessionData
import net.serlith.jet.util.constantTimeEquals
import net.serlith.jet.util.randomHex
import org.slf4j.LoggerFactory
import org.springframework.http.codec.ServerSentEvent
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.TimeUnit

@Service
class SessionService {

    private final val logger = LoggerFactory.getLogger(this::class.java)

    private final val cache: ConcurrentMap<String, SessionData> = ConcurrentHashMap()
    private final val encoder = Base64.getEncoder()

    final fun submitProfiler(key: String, ownerId: Long): String {
        val secret = String.randomHex()
        this.cache[key] = SessionData(ownerId, secret)
        return secret
    }

    final fun canWrite(key: String, userId: Long, secret: String): Boolean {
        val session = this.cache[key] ?: return false
        return session.ownerId == userId && constantTimeEquals(session.secret, secret.lowercase())
    }

    /**
     * The data stream of a live session, or null if the session is not live.
     */
    final fun streamData(key: String): Flux<ServerSentEvent<String>>? {
        return this.cache[key]?.data?.stream()
    }

    /**
     * The timeline stream of a live session, or null if the session is not live.
     */
    final fun streamTimeline(key: String): Flux<ServerSentEvent<String>>? {
        return this.cache[key]?.timeline?.stream()
    }

    final fun submitDataToCache(key: String, data: ByteArray) {
        this.cache[key]?.offerData(this.encoder.encodeToString(data))
    }

    final fun submitTimelineToCache(key: String, data: ByteArray) {
        this.cache[key]?.offerTimeline(this.encoder.encodeToString(data))
    }

    final fun isProfilerLive(key: String): Boolean {
        return this.cache.containsKey(key)
    }

    private final fun dropSession(key: String, session: SessionData) {
        session.close()
        this.logger.info("Live profiling session for $key just ended")
    }

    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    fun cleanupProfilers() {
        val current = Instant.now()
        this.cache.forEach { (key, _) ->
            this.cache.compute(key) { _, data ->
                if (data == null) {
                    return@compute null
                }

                if (Duration.between(data.createdAt, current).seconds > TimeUnit.MINUTES.toSeconds(18)) {
                    this.dropSession(key, data)
                    return@compute null
                }

                if (Duration.between(data.updatedAt, current).seconds > TimeUnit.SECONDS.toSeconds(30)) {
                    this.dropSession(key, data)
                    return@compute null
                }

                return@compute data
            }
        }
    }

}