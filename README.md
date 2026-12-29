# Tornado API Java SDK

Every method, option and default: [REFERENCE.md](https://github.com/Velys-Software/tornado-java-sdk/blob/main/REFERENCE.md).

Official Java client for [Tornado API](https://tornadoapi.io): send a YouTube or Spotify URL, and the video or audio file is delivered to your own storage (S3-compatible, Azure Blob, Google Cloud Storage, Alibaba OSS).

- Product page: https://tornadoapi.io/youtube-downloader-api
- API documentation: https://docs.tornadoapi.io

Java 17 or later, standard `java.net.http.HttpClient`, one dependency (Jackson for JSON). Works from Kotlin.

## Installation

Build the SDK from source and install it into your local Maven repository (`~/.m2`):

```bash
git clone --branch v0.2.0 https://github.com/Velys-Software/tornado-java-sdk.git
cd tornado-java-sdk
mvn install
```

Then declare the dependency. Maven resolves it from your local repository:

```xml
<dependency>
  <groupId>io.tornadoapi</groupId>
  <artifactId>tornado-sdk</artifactId>
  <version>0.2.0</version>
</dependency>
```

Gradle (Kotlin DSL) needs `mavenLocal()` in its repositories:

```kotlin
repositories {
    mavenLocal()
    mavenCentral() // for Jackson
}
dependencies {
    implementation("io.tornadoapi:tornado-sdk:0.2.0")
}
```

Registry package coming soon.

## Quick start

```java
import io.tornadoapi.sdk.TornadoClient;
import io.tornadoapi.sdk.model.*;

TornadoClient tornado = TornadoClient.create(System.getenv("TORNADO_API_KEY"));
CreateJobResponse created = tornado.createJob(
        CreateJobRequest.builder("https://www.youtube.com/watch?v=VIDEO_ID")
                .format("mp4").maxResolution("1080").build());
Job job = tornado.waitForJob(created.jobId());
System.out.println(job.status() + " " + job.s3Url());
```

Create one `TornadoClient` and share it: it is thread-safe. Calls are blocking.

## Waiting for a job

`waitForJob` polls `GET /jobs/{id}` until the job reaches a final status (`Completed`, `Failed`, `Warning`, `Skipped`, `Cancelled`, `CancelledByAdmin`) and returns it. A failed job is returned, not thrown, so check its status:

```java
Job job = tornado.waitForJob(jobId, WaitOptions.of(Duration.ofSeconds(5), Duration.ofHours(2)));

switch (job.status()) {
    case COMPLETED -> download(job.s3Url());            // use the URL unchanged, query string included
    case WARNING -> {
        if ("age_restricted".equals(job.failureKind())) {
            // record the outcome: the video is restricted to signed-in adult viewers
        }
        markUnavailable(job.url(), job.failureKind(), job.error());
    }
    case FAILED -> tornado.retryJob(job.id());          // creates a new job
    default -> { }                                      // Skipped, Cancelled, CancelledByAdmin
}
```

The default is one request every 3 seconds for at most 30 minutes. The maximum wait also bounds the requests and their retries; only the last request can pass it, by 1 second at most. When it is reached, `TornadoWaitTimeoutException` is thrown with the last job seen (`null` if no request succeeded); the job is **not** cancelled and keeps running on the server. Long videos can take a while: keep polling or use a webhook rather than cancelling and resubmitting, since a job cancelled while downloading is billed for the data already downloaded.

A `Completed` job can carry a notice, which is not an error. `job.contentNotice()` is set when the file does not start at the beginning of the video, because the first part of a live replay could not be retrieved; `estimatedStartSeconds()` tells where it starts. `job.reencodingNotice()` is set when a requested conversion was not applied; creation responses announce it too. The `job_completed` webhook carries both.

## Other operations

```java
// Playlists, channels and Spotify shows create a batch (large ones: see "Retries and timeouts")
CreateJobResponse batch = tornado.createJob("https://open.spotify.com/show/7iQXmUT7XGuZSzAMjoNWlX");
if (batch.isBatch()) {
    Batch progress = tornado.waitForBatch(batch.batchId(), WaitOptions.of(Duration.ofSeconds(10), Duration.ofHours(6)));
}

// Up to 100 jobs in one request, sharing the same options.
// The API can accept only some of them: submit the rejected positions again.
List<BulkJobItem> items = List.of(
        BulkJobItem.of("https://www.youtube.com/watch?v=VIDEO_ID", "first"),
        BulkJobItem.of("https://www.youtube.com/watch?v=VIDEO_ID_2"));
List<String> jobIds = new ArrayList<>();
for (int round = 0; round < 3 && !items.isEmpty(); round++) {
    BulkJobResponse bulk = tornado.createBulkJobs(BulkJobRequest.builder()
            .addJobs(items).folder("webinars").format("mp4").build());
    jobIds.addAll(bulk.jobIds());
    items = bulk.rejectedJobs().stream().map(items::get).toList();
}
// items now holds what was refused every time.

// Several excerpts of one video, one job
tornado.createJob(CreateJobRequest.builder(url).clips(Clip.of("00:00:10", "00:00:40"), Clip.of("90", "120")).build());

// Inline storage for one job, or a saved destination by provider
tornado.createJob(CreateJobRequest.builder(url)
        .storage(InlineStorage.s3("https://s3.us-east-1.amazonaws.com", "my-videos", "us-east-1", accessKey, secretKey))
        .build());
tornado.createJob(CreateJobRequest.builder(url).storageProvider(StorageProvider.GCS).build());

JobList failed = tornado.listJobs(ListJobsParams.builder().status(JobStatus.FAILED).limit(50).build());
tornado.cancelJob(jobId);
tornado.retryJob(jobId);
tornado.deleteJobFile(jobId);

Metadata meta = tornado.getMetadata(url);
IsShortResult kind = tornado.isShort(url);
SpotifyShowVideo show = tornado.spotifyShowHasVideo("11VjrLJfoiNvgjjqov4RWh");
Usage usage = tornado.getUsage();
```

Warning from the API documentation: a YouTube URL containing a genuine playlist ID (`list=PL...`, `UU...`, `OL...`) or a channel URL downloads the whole playlist or channel as a batch.

## Webhooks

`TornadoWebhooks` covers what the documentation describes.

**Organization endpoints with "Simple key" verification** (configured in the dashboard): accept a request only when its `X-Tornado-Webhook-Key` header equals the key shown when the endpoint was created. The comparison runs in constant time.

```java
import com.sun.net.httpserver.HttpServer;
import io.tornadoapi.sdk.webhook.*;

HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
server.createContext("/webhooks/tornado", exchange -> {
    byte[] raw = exchange.getRequestBody().readAllBytes();
    String received = exchange.getRequestHeaders().getFirst(TornadoWebhooks.KEY_HEADER);
    if (!TornadoWebhooks.verifyKey(received, System.getenv("TORNADO_WEBHOOK_KEY"))) {
        exchange.sendResponseHeaders(401, -1);
        exchange.close();
        return;
    }
    WebhookEvent event = TornadoWebhooks.parseEvent(raw);
    // Deduplicate event.deliveryId() before acting; job fields are in event.data().
    exchange.sendResponseHeaders(200, -1);
    exchange.close();
});
server.start();
```

**Per-job webhooks** (`webhookUrl(...)` on a job) carry a `type`:

```java
WebhookEvent event = TornadoWebhooks.parseEvent(raw);
switch (event.eventType()) {
    case JOB_COMPLETED -> store(event.jobId(), event.key(), event.s3Url());
    case JOB_FAILED, JOB_WARNING -> log(event.jobId(), event.failureKind(), event.error());
    case JOB_SKIPPED -> log(event.jobId(), null, event.reason());
    case BATCH_COMPLETED -> log(event.batchId(), event.status(), null);
    default -> { }  // JOB_PROCESSING, PROGRESS, UNKNOWN
}
```

When signing is enabled for your key, the `X-Tornado-Signature` header has the form `t=<unix-seconds>,v1=<hex-hmac>`. `TornadoWebhooks.parseSignature(header, Duration.ofMinutes(5))` parses it and rejects timestamps outside your replay window; `WebhookSignature.matches(expectedHex)` compares in constant time. The public documentation does not specify the HMAC algorithm or the exact signed message, so the SDK does not compute the HMAC: compute it over the raw request bytes as described by the signing contract of your account. Never treat a missing signature as verified.

Return a 2xx quickly and handle duplicate deliveries.

## Errors

Every exception is unchecked and extends `TornadoException`.

| Exception | When |
|---|---|
| `BadRequestException` | HTTP 400, 413, 415, 422 |
| `AuthenticationException` | HTTP 401 (missing, unknown or revoked key) |
| `PermissionDeniedException` | HTTP 403 (`trial_expired`, `key_paused`, `budget_paused`, `subscription_suspended`, storage quota, IP not allowed...) |
| `NotFoundException` | HTTP 404 |
| `ConflictException` | HTTP 409 |
| `RateLimitException` | HTTP 429 |
| `ServerException` | HTTP 5xx |
| `TornadoApiException` | any other non-2xx status (base class of the above) |
| `TornadoConnectionException` / `TornadoTimeoutException` | no complete HTTP response / request timeout |
| `TornadoWaitTimeoutException` | `waitForJob` or `waitForBatch` reached its maximum wait |

`TornadoApiException` exposes `getStatusCode()`, `getErrorCode()` (the `error` field: a stable code such as `rate_limit_exceeded`, or a sentence), `getApiMessage()` (the `message` field, or the plain-text body), `getBody()`, `getBodyJson()` and `getRetryAfter()`. Branch on the status first, then on the error code when the endpoint documents one.

```java
try {
    tornado.createJob(url);
} catch (PermissionDeniedException e) {
    if ("budget_paused".equals(e.getErrorCode())) { /* raise or remove the budget cap */ }
} catch (RateLimitException e) {
    Duration wait = e.getRetryAfter();
}
```

## Retries and timeouts

- 429 and 5xx responses (except 501) are retried up to `maxRetries` times (default 3) with an increasing delay (500 ms, 1 s, 2 s... plus a little jitter).
- When the response carries retry advice (`Retry-After` header, or `retry_after` in the JSON body), the SDK waits exactly that long. If the advice is longer than `maxRetryDelay` (default 60 s), the SDK does not shorten it: it throws, and `getRetryAfter()` tells you when to come back.
- Requests that create jobs (`createJob`, `createBulkJobs`, `retryJob`) are retried on 429, but on 5xx only for a 503 that carries retry advice, and never after a network error: the documentation warns that a failed admission can follow a write that did happen. On such an error, list your jobs before submitting again.
- When the API confirmed a creation (2xx) but the rest of its answer was lost, the exception message says that the job was created and its ID lost.
- Every other request is also retried after a network error or a timeout: reads, `cancelJob`, `deleteJobFile`, `renameBatchJobs` and `startBatch`. The lost attempt may have done the work, so when the retry gets a 400, `cancelJob` reads the job and returns normally if it is `Cancelled`, and `deleteJobFile` throws the first failure instead of that 400.

Creating the batch of a large playlist, channel or show can take minutes, because the API lists every video before it answers. Use a client with a longer `requestTimeout` for these URLs. Beyond about 2 minutes, a gateway can answer 5xx while the batch is still created. After a timeout or a 5xx, look for the batch before sending the URL again, or you may create and pay for a second one: the jobs of `listJobs(...)` carry the `batchId()` they belong to.

```java
TornadoClient tornado = TornadoClient.builder()
        .apiKey(System.getenv("TORNADO_API_KEY"))
        .requestTimeout(Duration.ofSeconds(90))   // per HTTP request, body included, default 60 s
        .connectTimeout(Duration.ofSeconds(5))    // default 10 s
        .maxRetries(5)                            // default 3, 0 disables retries
        .initialRetryDelay(Duration.ofSeconds(1)) // default 500 ms
        .maxRetryDelay(Duration.ofSeconds(30))    // default 60 s
        .build();
```

You can pass your own `java.net.http.HttpClient` with `.httpClient(...)` (proxy, executor). `build()` throws `IllegalArgumentException` if it follows redirects: keep the JDK default, `HttpClient.Redirect.NEVER`.

## Security

- The API key is sent only in the `x-api-key` header. It never appears in `toString()`, exception messages or exception bodies (an echo by the server is replaced with `[REDACTED]`). The SDK writes no logs.
- `CreateJobRequest.toString()` and `InlineStorage.toString()` never print cookies or storage credentials.
- Redirects are not followed, so the key is never replayed to another host.
- Every request carries `User-Agent: tornado-sdk-java/0.2.0`.

## Kotlin

```kotlin
val tornado = TornadoClient.create(System.getenv("TORNADO_API_KEY"))
val created = tornado.createJob(CreateJobRequest.builder(url).format("mp4").build())
val job = tornado.waitForJob(created.jobId)
if (job.status == JobStatus.COMPLETED) println(job.s3Url)
```

Response models are Java records, read as properties from Kotlin. Fields the API can omit come back as `null`: treat them as nullable.

## Development

Tests run against a local `com.sun.net.httpserver.HttpServer`; they never call the real API.

```bash
docker run --rm --memory 2g -v "$PWD":/work -w /work maven:3.9-eclipse-temurin-17 mvn -q test
# with the Kotlin usage test:
docker run --rm --memory 2g -v "$PWD":/work -w /work maven:3.9-eclipse-temurin-17 mvn -q -Pkotlin test
```

## Content and rights

Only submit content you own, have licensed, or are otherwise authorized to use. A public URL does not grant the right to copy or reuse its content. Use of the API is subject to the [Terms of Service](https://tornadoapi.io/terms) and the [Acceptable Use Policy](https://tornadoapi.io/acceptable-use). Rights holders can report content at [tornadoapi.io/notice-and-takedown](https://tornadoapi.io/notice-and-takedown).

## License

MIT, see [LICENSE](LICENSE).
