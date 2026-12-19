package net.serlith.jet.util

import org.springframework.http.codec.ServerSentEvent
import reactor.core.publisher.BaseSubscriber
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionChannelTest {

    private fun names(events: List<ServerSentEvent<String>>): List<String> {
        return events.map { event -> if (event.event() != null) "END" else event.data()!! }
    }

    @Test
    fun `viewer gets the backlog, later samples and the terminate event`() {
        val channel = SessionChannel()
        channel.offer("a")
        channel.offer("b")

        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val done = CountDownLatch(1)
        channel.stream().doOnComplete(done::countDown).subscribe(received::add)

        channel.offer("c")
        channel.close()

        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("a", "b", "c", "END"), this.names(received))
    }

    @Test
    fun `session ending while a slow viewer is still replaying loses nothing`() {
        val channel = SessionChannel()
        for (i in 0 until 20) {
            channel.offer("s$i")
        }

        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val done = CountDownLatch(1)
        channel.stream()
            .delayElements(Duration.ofMillis(10))
            .doOnComplete(done::countDown)
            .subscribe(received::add)

        // Both arrive long before the paced replay is over
        channel.offer("late")
        channel.close()

        assertTrue(done.await(10, TimeUnit.SECONDS))
        assertEquals((0 until 20).map { i -> "s$i" } + listOf("late", "END"), this.names(received))
    }

    @Test
    fun `a viewer without demand does not lose samples or the terminate event`() {
        val channel = SessionChannel()
        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val done = CountDownLatch(1)
        val subscriber = object : BaseSubscriber<ServerSentEvent<String>>() {
            override fun hookOnSubscribe(subscription: org.reactivestreams.Subscription) {}
            override fun hookOnNext(value: ServerSentEvent<String>) {
                received.add(value)
            }
            override fun hookOnComplete() {
                done.countDown()
            }
        }
        channel.stream().subscribe(subscriber)

        channel.offer("a")
        channel.offer("b")
        channel.close()
        assertEquals(0, received.size)

        subscriber.request(Long.MAX_VALUE)
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("a", "b", "END"), this.names(received))
    }

    @Test
    fun `opening a closed channel replays everything and terminates`() {
        val channel = SessionChannel()
        channel.offer("a")
        channel.close()
        channel.offer("ignored")

        val received = channel.stream().collectList().block(Duration.ofSeconds(5))!!
        assertEquals(listOf("a", "END"), this.names(received))
    }

    @Test
    fun `viewers joining while samples are offered see each sample exactly once and in order`() {
        val channel = SessionChannel()
        val total = 2000
        val results = CopyOnWriteArrayList<List<String>>()
        val viewers = 8
        val done = CountDownLatch(viewers)

        val producer = thread {
            for (i in 0 until total) {
                channel.offer("s$i")
            }
            channel.close()
        }
        repeat(viewers) {
            thread {
                val received = channel.stream().collectList().block(Duration.ofSeconds(20))!!
                results.add(this.names(received))
                done.countDown()
            }
        }

        producer.join()
        assertTrue(done.await(20, TimeUnit.SECONDS))
        val expected = (0 until total).map { i -> "s$i" } + "END"
        for (result in results) {
            assertEquals(expected, result)
        }
    }

    @Test
    fun `a viewer that leaves is forgotten and the others keep receiving`() {
        val channel = SessionChannel()
        val left = channel.stream().subscribe()
        val received = CopyOnWriteArrayList<ServerSentEvent<String>>()
        val done = CountDownLatch(1)
        channel.stream().doOnComplete(done::countDown).subscribe(received::add)

        left.dispose()
        channel.offer("a")
        channel.close()

        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("a", "END"), this.names(received))
    }

}
