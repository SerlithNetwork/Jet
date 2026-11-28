package net.serlith.jet.service

import net.serlith.jet.util.SessionData
import net.serlith.jet.util.constantTimeEquals
import net.serlith.jet.util.randomHex
import org.slf4j.LoggerFactory
import org.springframework.http.codec.ServerSentEvent
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import reactor.core.publisher.Flux
import reactor.core.publisher.Sinks
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.TimeUnit

@Service
class SessionService {

    private final val logger = LoggerFactory.getLogger(this::class.java)

    private final val dataStreams: ConcurrentMap<String, Sinks.Many<ServerSentEvent<String>>> = ConcurrentHashMap()
    private final val timelineStreams: ConcurrentMap<String, Sinks.Many<ServerSentEvent<String>>> = ConcurrentHashMap()

    private final val cache: ConcurrentMap<String, SessionData> = ConcurrentHashMap()
    private final val encoder = Base64.getEncoder()
    private final val terminate = ServerSentEvent.builder($$"flare$terminated")
        .event($$"flare$terminated")
        .build()

    final fun getOrCreateDataStream(key: String): Sinks.Many<ServerSentEvent<String>> {
        return this.dataStreams.computeIfAbsent(key) {
            Sinks.many().multicast().directBestEffort()
        }
    }

    final fun completeDataStream(key: String) {
        this.dataStreams.remove(key)?.let {
            it.tryEmitNext(this.terminate)
            it.tryEmitComplete()
        }
    }

    final fun getOrCreateTimelineStream(key: String): Sinks.Many<ServerSentEvent<String>> {
        return this.timelineStreams.computeIfAbsent(key) {
            Sinks.many().multicast().directBestEffort()
        }
    }

    final fun completeTimelineStream(key: String) {
        this.timelineStreams.remove(key)?.let {
            it.tryEmitNext(this.terminate)
            it.tryEmitComplete()
        }
    }

    final fun submitProfiler(key: String, ownerId: Long): String {
        val secret = String.randomHex()
        this.cache[key] = SessionData(ownerId, secret)
        return secret
    }

    final fun canWrite(key: String, userId: Long, secret: String): Boolean {
        val session = this.cache[key] ?: return false
        return session.ownerId == userId && constantTimeEquals(session.secret, secret.lowercase())
    }

    final fun loadDataFromCache(key: String): Flux<String> {
        return this.cache[key]?.let { Flux.fromIterable(it.data) } ?: Flux.empty()
    }

    final fun loadTimelineFromCache(key: String): Flux<String> {
        return this.cache[key]?.let { Flux.fromIterable(it.timeline) } ?: Flux.empty()
    }

    final fun submitDataToCache(key: String, data: ByteArray) {
        val encoded = this.encoder.encodeToString(data)
        this.cache[key]?.offerData(encoded)
        this.dataStreams[key]?.tryEmitNext(
            ServerSentEvent.builder(encoded).build()
        )
    }

    final fun submitTimelineToCache(key: String, data: ByteArray) {
        val encoded = this.encoder.encodeToString(data)
        this.cache[key]?.offerTimeline(encoded)
        this.timelineStreams[key]?.tryEmitNext(
            ServerSentEvent.builder(encoded).build()
        )
    }

    final fun isProfilerLive(key: String): Boolean {
        return this.cache.contains(key)
    }

    private final fun dropSessions(key: String) {
        this.completeDataStream(key)
        this.completeTimelineStream(key)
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
                    this.dropSessions(key)
                    return@compute null
                }

                if (Duration.between(data.updatedAt, current).seconds > TimeUnit.SECONDS.toSeconds(30)) {
                    this.dropSessions(key)
                    return@compute null
                }

                return@compute data
            }
        }
    }

}