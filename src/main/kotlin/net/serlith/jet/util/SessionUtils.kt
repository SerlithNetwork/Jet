package net.serlith.jet.util

import org.springframework.http.codec.ServerSentEvent
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import reactor.core.publisher.Sinks
import java.time.Instant

/**
 * One stream of a live session: everything received so far, plus the viewers currently following it.
 *
 * Taking the backlog and registering a viewer happen under the same lock as appending a sample, so a viewer gets
 * every sample exactly once, whatever arrives or ends while it is still being replayed. Each viewer has its own
 * buffer, so a slow one never loses a sample or the terminate event.
 */
class SessionChannel {

    companion object {
        val TERMINATE: ServerSentEvent<String> = ServerSentEvent.builder($$"flare$terminated")
            .event($$"flare$terminated")
            .build()
    }

    private val lock = Any()
    private val backlog = ArrayList<String>()
    private val viewers = HashSet<Sinks.Many<ServerSentEvent<String>>>()
    private var closed = false

    fun offer(encoded: String) {
        synchronized(this.lock) {
            if (this.closed) {
                return
            }
            this.backlog.add(encoded)

            val event = ServerSentEvent.builder(encoded).build()
            // Emitting can end a viewer, which removes it from the set: iterate over a copy
            for (viewer in this.viewers.toList()) {
                viewer.tryEmitNext(event)
            }
        }
    }

    /**
     * The backlog followed by everything that arrives later, ending with the terminate event.
     */
    fun stream(): Flux<ServerSentEvent<String>> {
        return Flux.defer {
            synchronized(this.lock) {
                val replay = Flux.fromIterable(ArrayList(this.backlog)).map { encoded ->
                    ServerSentEvent.builder(encoded).build()
                }
                if (this.closed) {
                    return@defer replay.concatWith(Mono.just(TERMINATE))
                }

                val viewer = Sinks.many().unicast().onBackpressureBuffer<ServerSentEvent<String>>()
                this.viewers.add(viewer)
                return@defer replay.concatWith(viewer.asFlux()).doFinally {
                    synchronized(this.lock) {
                        this.viewers.remove(viewer)
                    }
                }
            }
        }
    }

    fun close() {
        synchronized(this.lock) {
            if (this.closed) {
                return
            }
            this.closed = true

            for (viewer in this.viewers.toList()) {
                viewer.tryEmitNext(TERMINATE)
                viewer.tryEmitComplete()
            }
            this.viewers.clear()
        }
    }

}

class SessionData(
    val ownerId: Long,
    val secret: String,
) {

    val data = SessionChannel()
    val timeline = SessionChannel()

    val createdAt: Instant = Instant.now()

    @Volatile
    var updatedAt: Instant = Instant.now()
        private set

    fun offerData(data: String) {
        this.updatedAt = Instant.now()
        this.data.offer(data)
    }

    fun offerTimeline(data: String) {
        this.updatedAt = Instant.now()
        this.timeline.offer(data)
    }

    fun close() {
        this.data.close()
        this.timeline.close()
    }

}
