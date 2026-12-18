package net.serlith.jet.service

import net.serlith.jet.schema.Tables
import net.serlith.jet.types.storage.StorageType
import net.serlith.jet.util.SampleFrameDecoder
import net.serlith.jet.util.SampleFrameEncoder
import org.jooq.DSLContext
import org.jooq.DatePart
import org.jooq.Record
import org.jooq.Table
import org.jooq.TableField
import org.jooq.impl.DSL
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.http.HttpStatus
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import software.amazon.awssdk.core.async.AsyncRequestBody
import software.amazon.awssdk.core.async.AsyncResponseTransformer
import software.amazon.awssdk.services.s3.S3AsyncClient
import software.amazon.awssdk.services.s3.model.Delete
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.ObjectIdentifier
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@Service
@ConditionalOnProperty(name = ["jet.s3.enabled"], havingValue = "true", matchIfMissing = false)
class ProfileArchiveService (
    private val dsl: DSLContext,
    private val s3Client: S3AsyncClient,
    private val sessionService: SessionService,
) {

    @Value($$"${jet.s3.bucket}")
    private lateinit var bucket: String

    private final val logger = LoggerFactory.getLogger(ProfileArchiveService::class.java)

    private final val profilesPrefix = "jet/profiles"
    private final val thumbnailsPrefix = "jet/thumbnails"

    private final val archiveAfterMinutes = 20
    private final val sweepBatchSize = 20
    private final val sweepConcurrency = 2
    private final val deleteBatchSize = 1000
    private final val rowDeleteBatchSize = 1000

    private final val maxFrameSize = 64 * 1024 * 1024

    private final val archiveTimeout = Duration.ofMinutes(10)

    private final val sweepRunning = AtomicBoolean(false)

    private data class ArchivedStream(
        val ids: List<Long>,
    )

    private fun dataObjectKey(key: String) = "${this.profilesPrefix}/$key/data"
    private fun timelineObjectKey(key: String) = "${this.profilesPrefix}/$key/timeline"
    private fun thumbnailObjectKey(key: String) = "${this.thumbnailsPrefix}/$key.png"


    fun archive(key: String): Mono<Boolean> {
        return Mono.from(
            this.dsl.select(Tables.FLARE_PROFILE.STORAGE)
                .from(Tables.FLARE_PROFILE)
                .where(Tables.FLARE_PROFILE.PROFILE_KEY.eq(key))
        ).flatMap { record ->
            if (record.value1() != StorageType.LOCAL.name) {
                return@flatMap Mono.just(false)
            }

            // Data first, then timeline, so only one payload is held in memory at a time
            return@flatMap this.archiveStream(
                key,
                this.dataObjectKey(key),
                Tables.FLARE_SAMPLE_DATA,
                Tables.FLARE_SAMPLE_DATA.ID,
                Tables.FLARE_SAMPLE_DATA.PROFILE_KEY,
                Tables.FLARE_SAMPLE_DATA.RAW,
                Tables.FLARE_SAMPLE_DATA.CREATED_AT,
            ).flatMap { data ->
                this.archiveStream(
                    key,
                    this.timelineObjectKey(key),
                    Tables.FLARE_SAMPLE_TIMELINE,
                    Tables.FLARE_SAMPLE_TIMELINE.ID,
                    Tables.FLARE_SAMPLE_TIMELINE.PROFILE_KEY,
                    Tables.FLARE_SAMPLE_TIMELINE.RAW,
                    Tables.FLARE_SAMPLE_TIMELINE.CREATED_AT,
                ).flatMap { timeline ->
                    this.commitArchive(key, data, timeline)
                }
            }
        }.defaultIfEmpty(false)
    }

    private fun <R : Record> archiveStream(
        key: String,
        objectKey: String,
        table: Table<R>,
        idField: TableField<R, Long>,
        keyField: TableField<R, String>,
        rawField: TableField<R, ByteArray>,
        createdAtField: TableField<R, LocalDateTime>,
    ): Mono<ArchivedStream> {
        return Flux.from(
            this.dsl.select(idField, rawField)
                .from(table)
                .where(keyField.eq(key))
                .orderBy(createdAtField.asc(), idField.asc())
        ).collectList().flatMap { records ->
            val ids = records.map { record -> record.value1() }
            if (records.isEmpty()) {
                return@flatMap Mono.just(ArchivedStream(ids))
            }

            val payload = SampleFrameEncoder.encode(records.map { record -> record.value2() })
            return@flatMap Mono.fromFuture {
                this.s3Client.putObject(
                    PutObjectRequest.builder()
                        .bucket(this.bucket)
                        .key(objectKey)
                        .contentLength(payload.size.toLong())
                        .contentType("application/octet-stream")
                        .build(),
                    AsyncRequestBody.fromBytesUnsafe(payload)
                )
            }.thenReturn(ArchivedStream(ids))
        }
    }

    private fun commitArchive(key: String, data: ArchivedStream, timeline: ArchivedStream): Mono<Boolean> {
        return Flux.from(
            this.dsl.transactionPublisher { trx ->
                val ctx = trx.dsl()
                Mono.from(
                    ctx.update(Tables.FLARE_PROFILE)
                        .set(Tables.FLARE_PROFILE.STORAGE, StorageType.S3.name)
                        .set(Tables.FLARE_PROFILE.DATA_SAMPLES, data.ids.size)
                        .set(Tables.FLARE_PROFILE.TIMELINE_SAMPLES, timeline.ids.size)
                        .where(Tables.FLARE_PROFILE.PROFILE_KEY.eq(key))
                        .and(Tables.FLARE_PROFILE.STORAGE.eq(StorageType.LOCAL.name))
                ).flatMap { updated ->
                    if (updated != 1) {
                        return@flatMap Mono.just(false)
                    }
                    // Only the rows that went into the uploaded objects
                    return@flatMap this.deleteRows(ctx, Tables.FLARE_SAMPLE_DATA, Tables.FLARE_SAMPLE_DATA.ID, Tables.FLARE_SAMPLE_DATA.PROFILE_KEY, key, data.ids)
                        .then(this.deleteRows(ctx, Tables.FLARE_SAMPLE_TIMELINE, Tables.FLARE_SAMPLE_TIMELINE.ID, Tables.FLARE_SAMPLE_TIMELINE.PROFILE_KEY, key, timeline.ids))
                        .thenReturn(true)
                }
            }
        ).collectList().flatMap { results ->
            val archived = results.firstOrNull() ?: false
            if (archived) {
                this.logger.info("Archived profile $key to S3 (${data.ids.size} data samples, ${timeline.ids.size} timeline samples)")
                return@flatMap Mono.just(true)
            }

            // The profile was deleted while uploading: remove what was just uploaded
            return@flatMap Mono.from(
                this.dsl.selectCount()
                    .from(Tables.FLARE_PROFILE)
                    .where(Tables.FLARE_PROFILE.PROFILE_KEY.eq(key))
            ).flatMap { record ->
                if (record.value1() != 0) {
                    return@flatMap Mono.just(false)
                }
                return@flatMap this.delete(listOf(key)).thenReturn(false)
            }
        }
    }

    private fun <R : Record> deleteRows(
        ctx: DSLContext,
        table: Table<R>,
        idField: TableField<R, Long>,
        keyField: TableField<R, String>,
        key: String,
        ids: List<Long>,
    ): Mono<Void> {
        return Flux.fromIterable(ids.chunked(this.rowDeleteBatchSize))
            .concatMap { chunk ->
                Mono.from(
                    ctx.deleteFrom(table)
                        .where(keyField.eq(key))
                        .and(idField.`in`(chunk))
                )
            }.then()
    }


    fun readData(key: String, count: Int): Flux<ByteArray> {
        return this.read(key, this.dataObjectKey(key), count)
    }

    fun readTimeline(key: String, count: Int): Flux<ByteArray> {
        return this.read(key, this.timelineObjectKey(key), count)
    }

    private fun read(key: String, objectKey: String, count: Int): Flux<ByteArray> {
        if (count == 0) {
            return Flux.empty()
        }

        return Flux.defer {
            val decoder = SampleFrameDecoder(this.maxFrameSize)
            return@defer Mono.fromFuture {
                this.s3Client.getObject(
                    GetObjectRequest.builder()
                        .bucket(this.bucket)
                        .key(objectKey)
                        .build(),
                    AsyncResponseTransformer.toPublisher()
                )
            }.flatMapMany { response ->
                Flux.from(response)
            }.concatMapIterable { buffer ->
                decoder.feed(buffer)
            }.concatWith(Mono.fromRunnable {
                decoder.finish()
            })
        }.onErrorMap({ e -> e !is ResponseStatusException }) { e ->
            if (this.isNotFound(e)) {
                this.logger.error("Archived object $objectKey of profile $key is missing, expected $count samples")
            } else {
                this.logger.error("Failed to read archived object $objectKey of profile $key: ${e.message}")
            }
            return@onErrorMap ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR)
        }
    }

    private fun isNotFound(e: Throwable): Boolean {
        var current: Throwable? = e
        while (current != null) {
            if (current is NoSuchKeyException) {
                return true
            }
            if (current is S3Exception && current.statusCode() == 404) {
                return true
            }
            current = current.cause
        }
        return false
    }


    fun delete(keys: List<String>): Mono<Void> {
        val objectKeys = keys.flatMap { key ->
            listOf(this.dataObjectKey(key), this.timelineObjectKey(key), this.thumbnailObjectKey(key))
        }
        return Flux.fromIterable(objectKeys.chunked(this.deleteBatchSize))
            .concatMap { chunk ->
                Mono.fromFuture {
                    this.s3Client.deleteObjects(
                        DeleteObjectsRequest.builder()
                            .bucket(this.bucket)
                            .delete(
                                Delete.builder()
                                    .objects(chunk.map { objectKey -> ObjectIdentifier.builder().key(objectKey).build() })
                                    .quiet(true)
                                    .build()
                            )
                            .build()
                    )
                }.doOnNext { response ->
                    for (error in response.errors()) {
                        this.logger.warn("Failed to delete object ${error.key()}: ${error.code()} ${error.message()}")
                    }
                }.onErrorResume { e ->
                    this.logger.warn("Failed to delete ${chunk.size} objects: ${e.message}")
                    return@onErrorResume Mono.empty()
                }
            }.then()
    }


    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.MINUTES)
    fun sweep(): Mono<Void> {
        return Mono.defer {
            if (!this.sweepRunning.compareAndSet(false, true)) {
                this.logger.info("Previous archive sweep still running, skipping")
                return@defer Mono.empty()
            }

            return@defer Flux.from(
                this.dsl.select(Tables.FLARE_PROFILE.PROFILE_KEY)
                    .from(Tables.FLARE_PROFILE)
                    .where(Tables.FLARE_PROFILE.STORAGE.eq(StorageType.LOCAL.name))
                    .and(Tables.FLARE_PROFILE.CREATED_AT.lt(
                        DSL.localDateTimeSub(DSL.currentLocalDateTime(), DSL.inline(this.archiveAfterMinutes), DatePart.MINUTE)
                    ))
                    .orderBy(Tables.FLARE_PROFILE.CREATED_AT.asc())
                    .limit(this.sweepBatchSize)
            ).map { record ->
                return@map record.value1()
            }.filter { key ->
                return@filter !this.sessionService.isProfilerLive(key)
            }.flatMap({ key ->
                this.archive(key).timeout(this.archiveTimeout).onErrorResume { e ->
                    this.logger.warn("Failed to archive profile $key: ${e.message}")
                    return@onErrorResume Mono.just(false)
                }
            }, this.sweepConcurrency).onErrorResume { e ->
                this.logger.warn("Archive sweep failed: ${e.message}")
                return@onErrorResume Mono.empty()
            }.doFinally {
                this.sweepRunning.set(false)
            }.then()
        }
    }

}
