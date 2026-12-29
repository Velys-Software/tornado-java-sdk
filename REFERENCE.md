# Tornado Java SDK reference

Describes version 0.2.0 of the SDK. The [changelog](CHANGELOG.md) lists the differences with 0.1.0.

This page lists the main types and methods of the SDK. For a guided introduction, read the [README](README.md). For the meaning of every API field, read the [API documentation](https://docs.tornadoapi.io).

## Contents

- [Installation](#installation)
- [Client and options](#client-and-options)
- [Methods](#methods)
- [Job options](#job-options)
- [Job fields](#job-fields)
- [Waiting for completion](#waiting-for-completion)
- [Bulk requests and batches](#bulk-requests-and-batches)
- [Errors](#errors)
- [Retries and timeouts](#retries-and-timeouts)
- [Webhooks](#webhooks)
- [Examples](#examples)
- [Development and tests](#development-and-tests)
- [Publishing](#publishing)

## Installation

```bash
git clone --branch v0.2.0 https://github.com/Velys-Software/tornado-java-sdk.git
cd tornado-java-sdk
mvn install
```

```xml
<dependency>
  <groupId>io.tornadoapi</groupId>
  <artifactId>tornado-sdk</artifactId>
  <version>0.2.0</version>
</dependency>
```

- Package `io.tornadoapi.sdk`, Java 17 or later. It can be used from Kotlin.
- Uses the HTTP client of the JDK. The runtime dependency is Jackson.

## Client and options

```java
TornadoClient tornado = TornadoClient.create(System.getenv("TORNADO_API_KEY"));

TornadoClient custom = TornadoClient.builder()
        .apiKey(System.getenv("TORNADO_API_KEY"))
        .requestTimeout(Duration.ofSeconds(30))
        .maxRetries(5)
        .build();
```

| Builder method | Default | Meaning |
|---|---|---|
| `apiKey` | required | API key, sent in the `x-api-key` header |
| `baseUrl` | `https://api.tornadoapi.io` | API base URL; must be an absolute HTTP(S) URL |
| `requestTimeout` | 60 seconds | Timeout of one HTTP attempt, response body included |
| `connectTimeout` | 10 seconds | Timeout of the connection; ignored with `httpClient` |
| `maxRetries` | 3 | Extra attempts after the first one |
| `initialRetryDelay` | 500 ms | First wait |
| `maxRetryDelay` | 60 seconds | Longest wait |
| `httpClient` | internal client | Your own `java.net.http.HttpClient`; it must not follow redirects, which is the JDK default |

`build()` throws `IllegalArgumentException` for a key that is blank or that an HTTP header cannot carry, for an `HttpClient` that follows redirects, and for an initial delay longer than the maximum. The SDK reads no environment variable by itself.

## Methods

All methods are synchronous.

| Method | Route | Returns |
|---|---|---|
| `createJob(String url)`, `createJob(CreateJobRequest)` | `POST /jobs` | `CreateJobResponse` |
| `getJob(String id)` | `GET /jobs/{id}` | `Job` |
| `listJobs()`, `listJobs(ListJobsParams)` | `GET /jobs` | `JobList` |
| `cancelJob(String id)` | `DELETE /jobs/{id}` | `CancelJobResponse` |
| `retryJob(String id)` | `POST /jobs/{id}/retry` | `RetryJobResponse` |
| `deleteJobFile(String id)`, `deleteJobFile(String id, InlineStorage)` | `DELETE /jobs/{id}/file` | `DeleteFileResponse` |
| `waitForJob(String id)`, `waitForJob(String id, WaitOptions)` | polls `GET /jobs/{id}` | `Job` |
| `createBulkJobs(BulkJobRequest)` | `POST /jobs/bulk` | `BulkJobResponse` |
| `getBatch(String id)` | `GET /batch/{id}` | `Batch` |
| `renameBatchJobs(String id, List<BatchRename>)` | `PATCH /batch/{id}/jobs` | `RenameBatchJobsResponse` |
| `startBatch(String id)` | `POST /batch/{id}/start` | `StartBatchResponse` |
| `waitForBatch(String id)`, `waitForBatch(String id, WaitOptions)` | polls `GET /batch/{id}` | `Batch` |
| `getMetadata(String url)` | `POST /metadata` | `Metadata` |
| `isShort(String url)` | `POST /is-short` | `IsShortResult` |
| `spotifyShowHasVideo(String showId)` | `GET /spotify/show/{id}/hasVideo` | `SpotifyShowVideo` |
| `getUsage()` | `GET /usage` | `Usage` |

Requests and responses are in `io.tornadoapi.sdk.model`. `CreateJobResponse.isBatch()` tells whether the URL created a batch, and `allJobIds()` lists every job in both cases. `CancelJobResponse.isCancelling()` is true for a job that was already running.

The SDK does not manage account settings (saved destinations, notifications); use the dashboard.

## Job options

Use `CreateJobRequest.builder(url)` or `BulkJobRequest.builder()`, with one method per option.

| Option | API field | Bulk | Meaning |
|---|---|---|---|
| `format` | `format` | yes | Output container: `mp4`, `mkv`, `webm`, `mov`, `m4a`, `mp3`, `ogg`, `opus` |
| `videoCodec` | `video_codec` | yes | `copy`, `h264`, `h265`, `hevc`, `vp9`, `vp8` |
| `audioCodec` | `audio_codec` | yes | `copy`, `aac`, `opus`, `mp3`, `vorbis` |
| `audioBitrate` | `audio_bitrate` | yes | Audio bitrate, for example `192k` |
| `videoQuality` | `video_quality` | yes | CRF value, 0 to 51 (lower is better); used only when the video codec is not `copy` |
| `qualityPreset` | `quality_preset` | yes | `highest`, `high`, `medium`, `low`, `lowest` |
| `maxResolution` | `max_resolution` | yes | `best`, `2160`, `1440`, `1080`, `720`, `480`, `360`, `240`, `144`, `lowest` |
| `filename` | `filename` | per item | Output file name; for bulk, set it on each item |
| `folder` | `folder` | yes | Folder prefix of the delivered file |
| `audioOnly` | `audio_only` | yes | Deliver audio only; set the format explicitly |
| `downloadSubtitles` | `download_subtitles` | yes | Also deliver subtitles |
| `downloadThumbnail` | `download_thumbnail` | yes | Also deliver the thumbnail. Do not rely on it for YouTube: the job can complete without one |
| `clipStart` | `clip_start` | yes | Start of a single clip, for example `00:01:30` |
| `clipEnd` | `clip_end` | yes | End of a single clip |
| `clips` | `clips` | no | Several clips (1 to 100) from one source; cannot be combined with the single clip fields |
| `liveRecording` | `live_recording` | yes | Record a live stream |
| `liveFromStart` | `live_from_start` | yes | Record the live stream from its beginning |
| `maxDuration` | `max_duration` | yes | Maximum recording time of a live stream, in seconds. On-demand videos are delivered, and billed, in full |
| `waitForVideo` | `wait_for_video` | yes | Wait for a scheduled stream |
| `webhookUrl` | `webhook_url` | yes | URL that receives the job notifications |
| `enableProgressWebhook` | `enable_progress_webhook` | no | Also send `progress` notifications |
| `storage` | `storage` | no | Destination credentials for this job only |
| `storageProvider` | `storage_provider` | no | Use a destination saved on your account; exclusive with inline storage |
| `paused` | `paused` | no | Create a Spotify show batch without starting it |
| `cookies` | `cookies` | no | Cookies used for this job, treated as a secret |

The builders check some rules before sending: 1 to 100 clips, `clips` or `clipStart` and `clipEnd` but not both, `storage` or `storageProvider` but not both.

`clips` takes `Clip.of(start, end)` values. `storage` is built with a factory:

- `InlineStorage.s3(endpoint, bucket, region, accessKey, secretKey)`
- `InlineStorage.blob(accountName, container, accountKey, sasToken)`, with `null` for the credential you do not use
- `InlineStorage.gcs(projectId, bucket, serviceAccountJson)`
- `InlineStorage.oss(endpoint, bucket, accessKeyId, accessKeySecret)`

`withFolderPrefix` and `withBaseFolder` return a modified copy.

## Job fields

`Job` is a record. Read a field with its accessor, for example `job.s3Url()`.

| Field | Meaning |
|---|---|
| `id` | Job ID |
| `status` | Current status, see [Waiting for completion](#waiting-for-completion) |
| `step` | Processing step while the job runs |
| `s3Url` | Delivery URL of the main file; use it unchanged, query string included. Filled by `getJob` and `waitForJob`, empty in `listJobs` |
| `s3Key` | Storage key of the main file. Filled by `listJobs` only, empty after `getJob` and `waitForJob` |
| `subtitleUrl` | Delivery URL of the subtitles |
| `thumbnailUrl` | Delivery URL of the thumbnail |
| `clipFiles` | One entry per clip, in request order |
| `contentNotice` | Set on a full-video job whose file starts later than the video, because the first part of a live replay could not be retrieved |
| `reencodingNotice` | Set when the file was delivered without the conversion asked for |
| `fileSize` | Size of the delivered file, in bytes |
| `error` | Human-readable reason; the text can change |
| `errorType` | `error` or `warning` |
| `failureKind` | Stable reason code, for example `private` or `geo_blocked` |
| `failure` | Details of the typed failure |
| `title` | Title of the source |
| `batchId` | Parent batch, if any |
| `requestedQuality` | Quality requested |
| `actualQuality` | Quality delivered |
| `createdAt` | Creation time (Unix milliseconds) |
| `finishedAt` | End time (Unix milliseconds) |
| `webhookStatus` | State of the notification delivery |

`Job` also carries timing measurements and the options sent at creation. `isTerminal()` and `isCompleted()` test the status.

## Waiting for completion

`waitForJob` and `waitForBatch` poll until a final status, then return the object, whatever that status is. A failed job is not an exception: check `status()`.

| Status | Final | Meaning |
|---|---|---|
| `Pending` | no | Queued |
| `Processing` | no | In progress |
| `Completed` | yes | The file was delivered |
| `Failed` | yes | Technical failure, destination refusal or account refusal |
| `Warning` | yes | The content cannot be delivered (private, geo-blocked, and so on) |
| `Skipped` | yes | The job was skipped |
| `Cancelled` | yes | Cancelled through the API |
| `CancelledByAdmin` | yes | Cancelled by Tornado |

The `JobStatus` constants are `PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`, `WARNING`, `SKIPPED`, `CANCELLED`, `CANCELLED_BY_ADMIN`, and `UNKNOWN` for a value added later. `UNKNOWN` is not final.

| `WaitOptions` | Default, for jobs and batches |
|---|---|
| Poll interval | 3 seconds |
| Timeout | 30 minutes |

Build it with `WaitOptions.of(pollInterval, timeout)`, or change the defaults with `WaitOptions.defaults().withTimeout(...)` and `withPollInterval(...)`. When the time is over, `TornadoWaitTimeoutException` is thrown, with `getResourceId()`, `getTimeout()`, `getLastJob()` and `getLastBatch()`, which return `null` if no read succeeded. The limit also bounds the requests and their retries; only the last request can pass it, by 1 second at most.

## Bulk requests and batches

A bulk request and a batch are different things:

- A **bulk request** submits 1 to 100 URLs that share the same options. Its `batch_id` groups the jobs, but it cannot be read with `GET /batch/{id}`: follow each returned job ID. The API can accept only part of the list: compare the returned total with the number of URLs you sent. `rejectedJobs()` then gives the positions, from 0, of the items to submit again. It is empty when every item was accepted.
- A **batch** is created by the API when the URL of a job is a playlist, a channel or a Spotify show. It has its own status and counters. A video link that also names a playlist (`watch?v=…&list=PL…`) counts as a playlist: every video is downloaded, and each one is billed.

| Batch status | Meaning |
|---|---|
| `paused` | Created with the paused option, not started |
| `processing` | Children are running |
| `completed` | Every child succeeded |
| `finished` | Every child is done, some failed or were skipped |

Add items with `addJob(url)`, `addJob(url, filename)` or `addJobs(list)`. The request must hold 1 to 100 jobs (`BulkJobRequest.MAX_JOBS`).

`Batch.isDone()` is the test used by `waitForBatch`; a paused batch is never done. `doneCount()` and `progressPercent()` give the progress. `renameBatchJobs` takes `BatchRename.of(jobId, filename)` values and works on a paused batch only. For a long batch, pass a longer timeout than the default.

## Errors

All exceptions are unchecked and derive from `TornadoException`.

| Exception | Raised for |
|---|---|
| `TornadoApiException` | HTTP error, base of the seven classes below, down to `ServerException` |
| `BadRequestException` | 400, 413, 415, 422 |
| `AuthenticationException` | 401 |
| `PermissionDeniedException` | 403 |
| `NotFoundException` | 404 |
| `ConflictException` | 409 |
| `RateLimitException` | 429 |
| `ServerException` | 5xx |
| `TornadoConnectionException` | No complete HTTP response |
| `TornadoTimeoutException` | Timeout; derives from `TornadoConnectionException` |
| `TornadoWaitTimeoutException` | A wait reached its limit |
| `WebhookVerificationException` | Invalid webhook header or body |

`TornadoApiException` has `getStatusCode()`, `getErrorCode()`, `getApiMessage()`, `getRetryAfter()`, `getBody()`, `getBodyJson()` and `getHeaders()`.

Branch on the status and on the failure kind, not on the text of the error.

## Retries and timeouts

| Situation | Reads and repeatable calls | `createJob`, `createBulkJobs`, `retryJob` |
|---|---|---|
| 429 | retried | retried |
| 503 with a delay given by the API | retried | retried |
| Other 5xx, except 501 | retried | not retried |
| Network error or timeout | retried | not retried |

When the API accepted a creation but the answer was cut, nothing is sent again. The exception says that the job was created and its ID lost: find it with `listJobs`.

When the answer to `cancelJob` or `deleteJobFile` is lost, the next attempt can get a 400 because the first one worked. `cancelJob` then reads the job once and succeeds if it is `Cancelled`. `deleteJobFile` throws the first failure, not the misleading 400.

The wait doubles at each attempt, with up to 20% of random jitter. A delay given by the API is respected. A delay above `maxRetryDelay` is not waited: the exception is thrown at once.

The default HTTP client does not follow redirects.

**Before you submit again after an error:** an error without a response does not prove that nothing was created. The API can keep creating jobs, for example for a long channel, after the client gave up. Look at `listJobs` first, because a second submission is downloaded and billed too. The jobs of a batch carry its batch ID.

**Large playlists, channels and shows** can take minutes to list, and the API answers only once the list is complete. Use a client built with `.requestTimeout(Duration.ofMinutes(2))` for that call. Beyond about 2 minutes, a gateway can answer 5xx while the batch is still being created.

The end of a wait does not stop the job: it continues on the server. [Cancelling a job](https://docs.tornadoapi.io/api-reference/jobs/cancel) while it downloads is billed for the data already downloaded.

## Webhooks

Tornado has two families of notifications. Endpoints created for an organization in the dashboard use one of two modes, chosen there: a shared key in the `X-Tornado-Webhook-Key` header, or an HMAC signature in `X-Tornado-Signature`. In signature mode the shared key is not sent, so check the mode of your endpoint first. Notifications sent to the `webhook_url` of a job can carry an `X-Tornado-Signature` header of the form `t=<unix-seconds>,v1=<hex-hmac>` when signing is enabled for your key.

| Family | Event | Sent when |
|---|---|---|
| Job (`type`) | `job_processing` | The job started |
| Job | `job_completed` | The file was delivered |
| Job | `job_failed` | The job ended as `Failed` |
| Job | `job_warning` | The job ended as `Warning` |
| Job | `job_skipped` | The job ended as `Skipped` |
| Job | `progress` | The stage changed, only with the progress option |
| Job | `batch_completed` | Every child of a batch is done |
| Organization (`event`) | `job.completed` | A job completed |
| Organization | `job.failed` | A job failed or ended with a warning |

Helpers are in `io.tornadoapi.sdk.webhook`:

| Method of `TornadoWebhooks` | Role |
|---|---|
| `verifyKey(received, expected)` | Compares the shared key in constant time; returns a boolean |
| `parseSignature(header, tolerance)` | Parses the signature header and checks its age; returns a `WebhookSignature` |
| `parseEvent(rawBody)` | Decodes an event from `byte[]` or `String`; returns a `WebhookEvent` |

`WebhookEvent.isOrganizationEvent()` tells the family. `eventType()` gives a `WebhookEventType` for a job event; `event()` gives the name of an organization event. `DEFAULT_TOLERANCE` is 5 minutes. `KEY_HEADER` and `SIGNATURE_HEADER` hold the header names.

The SDK does not compute the HMAC. Compute it on the raw body as described by the signing contract of your key, then compare it with `WebhookSignature.matches(hexDigest)`.

Deliveries can be repeated. Deduplicate job events by event type and job ID (batch ID for `batch_completed`), and organization events by `delivery_id`. Answer with a 2xx status quickly and do long work in the background.

## Examples

Create a job and wait for it:

```java
import io.tornadoapi.sdk.TornadoClient;
import io.tornadoapi.sdk.WaitOptions;
import io.tornadoapi.sdk.model.CreateJobRequest;
import io.tornadoapi.sdk.model.CreateJobResponse;
import io.tornadoapi.sdk.model.Job;
import java.time.Duration;

TornadoClient tornado = TornadoClient.create(System.getenv("TORNADO_API_KEY"));
CreateJobResponse created = tornado.createJob(
        CreateJobRequest.builder("https://www.youtube.com/watch?v=VIDEO_ID")
                .format("mp4")
                .maxResolution("1080")
                .build());

if (!created.isBatch()) {
    Job job = tornado.waitForJob(created.jobId(),
            WaitOptions.defaults().withTimeout(Duration.ofMinutes(15)));
    System.out.println(job.isCompleted() ? job.s3Url() : job.status() + ": " + job.error());
}
```

Submit several URLs:

```java
List<BulkJobItem> items = List.of(
        BulkJobItem.of("https://www.youtube.com/watch?v=VIDEO_ID"),
        BulkJobItem.of("https://www.youtube.com/watch?v=VIDEO_ID_2", "second"));
BulkJobResponse bulk = tornado.createBulkJobs(
        BulkJobRequest.builder().addJobs(items).folder("my-folder").build());
System.out.println(bulk.jobIds());
List<BulkJobItem> again = bulk.rejectedJobs().stream().map(items::get).toList(); // submit these again
```

Verify an organization webhook (endpoint in shared key mode):

```java
static int handle(String receivedKey, byte[] rawBody) {
    if (!TornadoWebhooks.verifyKey(receivedKey, System.getenv("TORNADO_WEBHOOK_KEY"))) {
        return 401;
    }
    WebhookEvent event = TornadoWebhooks.parseEvent(rawBody);
    if (event.isOrganizationEvent()) {
        System.out.println(event.event() + " " + event.deliveryId());
    }
    return 200;
}
```

## Development and tests

```bash
mvn test
mvn -Pkotlin test
```

The second command also compiles and runs the Kotlin usage test. The [README](README.md#development) gives the same commands in a container. Tests use a local HTTP server and never call the real API. `DocumentationTest` compares the types with the fields of the API documentation. GitHub Actions runs the tests on Java 17 and 25, and the Kotlin test on Java 17.

| Path under `src/main/java/io/tornadoapi/sdk/` | Content |
|---|---|
| `TornadoClient.java` | Client, builder, retries, waits |
| `WaitOptions.java` | Poll settings |
| `model/` | Requests and responses |
| `webhook/` | Webhook helpers |
| `*Exception.java` | Exceptions |

## Publishing

The SDK is distributed by Git tags, such as `v0.2.0`. The version is set in `pom.xml` and in the constant `TornadoClient.VERSION`. The `release` profile of `pom.xml` prepares a publication to Maven Central with `mvn -Prelease deploy`. It needs an approved namespace, a publishing token and a signing key, and it does not publish automatically: a person confirms the upload. The repository contains no release automation.
