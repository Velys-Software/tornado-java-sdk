package io.tornadoapi.sdk;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.tornadoapi.sdk.model.Batch;
import io.tornadoapi.sdk.model.BatchRename;
import io.tornadoapi.sdk.model.BulkJobRequest;
import io.tornadoapi.sdk.model.BulkJobResponse;
import io.tornadoapi.sdk.model.CancelJobResponse;
import io.tornadoapi.sdk.model.CreateJobRequest;
import io.tornadoapi.sdk.model.CreateJobResponse;
import io.tornadoapi.sdk.model.DeleteFileResponse;
import io.tornadoapi.sdk.model.InlineStorage;
import io.tornadoapi.sdk.model.IsShortResult;
import io.tornadoapi.sdk.model.Job;
import io.tornadoapi.sdk.model.JobList;
import io.tornadoapi.sdk.model.ListJobsParams;
import io.tornadoapi.sdk.model.Metadata;
import io.tornadoapi.sdk.model.RenameBatchJobsResponse;
import io.tornadoapi.sdk.model.RetryJobResponse;
import io.tornadoapi.sdk.model.SpotifyShowVideo;
import io.tornadoapi.sdk.model.StartBatchResponse;
import io.tornadoapi.sdk.model.Usage;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Client for the Tornado API ({@code https://api.tornadoapi.io}).
 *
 * <pre>{@code
 * TornadoClient tornado = TornadoClient.create(System.getenv("TORNADO_API_KEY"));
 * CreateJobResponse created = tornado.createJob(
 *     CreateJobRequest.builder("https://www.youtube.com/watch?v=dQw4w9WgXcQ").format("mp4").build());
 * Job job = tornado.waitForJob(created.jobId());
 * }</pre>
 *
 * <p>Thread-safe: create one instance and share it. Calls are blocking; they work well from
 * virtual threads (Java 21+) or your own executor.
 *
 * <p><strong>Retries.</strong> Responses 429 and 5xx (except 501) are retried with an increasing
 * delay, at most {@link Builder#maxRetries(int)} times. When the response carries retry advice
 * ({@code Retry-After} header, or a {@code retry_after} field in the JSON body), the SDK waits
 * exactly that long; if the advice exceeds {@link Builder#maxRetryDelay(Duration)}, it gives up and
 * throws so that you can decide. Requests that create jobs ({@code POST /jobs},
 * {@code POST /jobs/bulk}, {@code POST /jobs/{id}/retry}) are retried on 5xx only for a 503 that
 * carries such advice, and never after a network error: the documentation warns that a failed
 * admission can follow a write that did happen, so a blind resend could create a duplicate job.
 *
 * <p>The API key is sent only in the {@code x-api-key} header. It never appears in
 * {@link #toString()}, exception messages or exception bodies.
 */
public final class TornadoClient {
    /** SDK version. */
    public static final String VERSION = "0.1.0";
    /** Value of the {@code User-Agent} header sent with every request. */
    public static final String USER_AGENT = "tornado-sdk-java/" + VERSION;
    /** Production API base URL. */
    public static final String DEFAULT_BASE_URL = "https://api.tornadoapi.io";

    static final String API_KEY_HEADER = "x-api-key";
    static final String REDACTED = "[REDACTED]";
    private static final int MAX_ERROR_TEXT = 2000;

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final String apiKey;
    private final String baseUrl;
    private final HttpClient http;
    private final Duration requestTimeout;
    private final int maxRetries;
    private final Duration initialRetryDelay;
    private final Duration maxRetryDelay;
    private final Ticker ticker;

    private TornadoClient(Builder b) {
        this.apiKey = b.apiKey;
        this.baseUrl = b.baseUrl;
        this.requestTimeout = b.requestTimeout;
        this.maxRetries = b.maxRetries;
        this.initialRetryDelay = b.initialRetryDelay;
        this.maxRetryDelay = b.maxRetryDelay;
        this.ticker = b.ticker;
        this.http = b.httpClient != null ? b.httpClient : HttpClient.newBuilder()
                .connectTimeout(b.connectTimeout)
                // Never follow redirects: the x-api-key header must not be replayed to another host.
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    /** Client with default settings for the given API key. */
    public static TornadoClient create(String apiKey) {
        return builder().apiKey(apiKey).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    // ---------------------------------------------------------------------------------------
    // Jobs
    // ---------------------------------------------------------------------------------------

    /**
     * {@code POST /jobs}: creates a download job, or a batch for a playlist, channel or Spotify
     * show URL (see {@link CreateJobResponse#isBatch()}).
     */
    public CreateJobResponse createJob(CreateJobRequest request) {
        Objects.requireNonNull(request, "request");
        return send("POST", "/jobs", null, request.toPayload(), true, CreateJobResponse.class);
    }

    /** {@code POST /jobs} with only a URL: every option takes its server default. */
    public CreateJobResponse createJob(String url) {
        return createJob(CreateJobRequest.of(url));
    }

    /** {@code GET /jobs/{id}}: current status of a job. */
    public Job getJob(String jobId) {
        return getJob(jobId, null);
    }

    private Job getJob(String jobId, Long deadline) {
        return send("GET", "/jobs/" + segment(jobId, "jobId"), null, null, false, Job.class, deadline);
    }

    /** {@code GET /jobs} with server defaults (20 newest jobs). */
    public JobList listJobs() {
        return listJobs(ListJobsParams.none());
    }

    /** {@code GET /jobs}: a page of jobs, newest first, optionally filtered by status. */
    public JobList listJobs(ListJobsParams params) {
        Objects.requireNonNull(params, "params");
        return send("GET", "/jobs", params.toQuery(), null, false, JobList.class);
    }

    /**
     * {@code DELETE /jobs/{id}}: cancels a queued or in-flight job. A job cancelled while
     * downloading is billed for the data already downloaded; see {@link CancelJobResponse#status()}.
     */
    public CancelJobResponse cancelJob(String jobId) {
        return send("DELETE", "/jobs/" + segment(jobId, "jobId"), null, null, false, CancelJobResponse.class);
    }

    /**
     * {@code POST /jobs/{id}/retry}: creates a new job from a Failed, Warning or client-Cancelled
     * job. Cookies of the original job are not reused.
     */
    public RetryJobResponse retryJob(String jobId) {
        return send("POST", "/jobs/" + segment(jobId, "jobId") + "/retry", null, null, true, RetryJobResponse.class);
    }

    /**
     * {@code DELETE /jobs/{id}/file} for a job delivered to a saved destination or to Tornado-managed
     * storage (no body).
     */
    public DeleteFileResponse deleteJobFile(String jobId) {
        return send("DELETE", "/jobs/" + segment(jobId, "jobId") + "/file", null, null, false, DeleteFileResponse.class);
    }

    /**
     * {@code DELETE /jobs/{id}/file} for a job created with inline S3-compatible storage: sends the
     * original {@code storage} block (same endpoint, bucket, folders, and credentials with delete
     * access).
     */
    public DeleteFileResponse deleteJobFile(String jobId, InlineStorage storage) {
        Objects.requireNonNull(storage, "storage");
        Map<String, Object> body = Collections.singletonMap("storage", storage.toPayload());
        return send("DELETE", "/jobs/" + segment(jobId, "jobId") + "/file", null, body, false, DeleteFileResponse.class);
    }

    /** Polls {@code GET /jobs/{id}} with {@link WaitOptions#defaults()} until the job is final. */
    public Job waitForJob(String jobId) {
        return waitForJob(jobId, WaitOptions.defaults());
    }

    /**
     * Polls {@code GET /jobs/{id}} until the job reaches a final status (Completed, Failed, Warning,
     * Skipped, Cancelled, CancelledByAdmin) and returns it. A failed job is returned, not thrown:
     * check {@link Job#status()}.
     *
     * @throws TornadoWaitTimeoutException when {@link WaitOptions#getTimeout()} elapses first (the
     *                                     job keeps running on the server)
     */
    public Job waitForJob(String jobId, WaitOptions options) {
        segment(jobId, "jobId");
        Objects.requireNonNull(options, "options");
        long deadline = ticker.nanoTime() + nanos(options.getTimeout());
        Job job = null;
        while (true) {
            try {
                job = getJob(jobId, deadline);
            } catch (TornadoConnectionException | RateLimitException | ServerException e) {
                if (deadline - ticker.nanoTime() > 0) {
                    throw e;
                }
                throw TornadoWaitTimeoutException.forJob(jobId, options.getTimeout(), job, e);
            }
            if (job.isTerminal()) {
                return job;
            }
            long remaining = deadline - ticker.nanoTime();
            if (remaining <= 0) {
                throw TornadoWaitTimeoutException.forJob(jobId, options.getTimeout(), job, null);
            }
            sleep(min(options.getPollInterval(), Duration.ofNanos(remaining)));
        }
    }

    // ---------------------------------------------------------------------------------------
    // Bulk and batches
    // ---------------------------------------------------------------------------------------

    /**
     * {@code POST /jobs/bulk}: up to 100 jobs in one request, sharing the same options. The
     * returned {@code batchId} has no {@code GET /batch/{id}} resource: follow each job.
     */
    public BulkJobResponse createBulkJobs(BulkJobRequest request) {
        Objects.requireNonNull(request, "request");
        return send("POST", "/jobs/bulk", null, request.toPayload(), true, BulkJobResponse.class);
    }

    /** {@code GET /batch/{id}}: progress of a playlist, channel or Spotify show batch. */
    public Batch getBatch(String batchId) {
        return getBatch(batchId, null);
    }

    private Batch getBatch(String batchId, Long deadline) {
        return send("GET", "/batch/" + segment(batchId, "batchId"), null, null, false, Batch.class, deadline);
    }

    /** {@code PATCH /batch/{id}/jobs}: renames episodes of a paused batch. */
    public RenameBatchJobsResponse renameBatchJobs(String batchId, List<BatchRename> renames) {
        Objects.requireNonNull(renames, "renames");
        List<Map<String, Object>> items = new ArrayList<>(renames.size());
        for (BatchRename r : renames) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("job_id", r.jobId());
            item.put("filename", r.filename());
            items.add(item);
        }
        Map<String, Object> body = Collections.singletonMap("renames", items);
        return send("PATCH", "/batch/" + segment(batchId, "batchId") + "/jobs", null, body, false,
                RenameBatchJobsResponse.class);
    }

    /** {@code POST /batch/{id}/start}: starts a paused batch (safe to repeat). */
    public StartBatchResponse startBatch(String batchId) {
        return send("POST", "/batch/" + segment(batchId, "batchId") + "/start", null, null, false,
                StartBatchResponse.class);
    }

    /** Polls {@code GET /batch/{id}} with {@link WaitOptions#defaults()} until the batch is over. */
    public Batch waitForBatch(String batchId) {
        return waitForBatch(batchId, WaitOptions.defaults());
    }

    /**
     * Polls {@code GET /batch/{id}} until {@link Batch#isDone()} and returns the batch.
     *
     * @throws TornadoWaitTimeoutException when {@link WaitOptions#getTimeout()} elapses first
     */
    public Batch waitForBatch(String batchId, WaitOptions options) {
        segment(batchId, "batchId");
        Objects.requireNonNull(options, "options");
        long deadline = ticker.nanoTime() + nanos(options.getTimeout());
        Batch batch = null;
        while (true) {
            try {
                batch = getBatch(batchId, deadline);
            } catch (TornadoConnectionException | RateLimitException | ServerException e) {
                if (deadline - ticker.nanoTime() > 0) {
                    throw e;
                }
                throw TornadoWaitTimeoutException.forBatch(batchId, options.getTimeout(), batch, e);
            }
            if (batch.isDone()) {
                return batch;
            }
            long remaining = deadline - ticker.nanoTime();
            if (remaining <= 0) {
                throw TornadoWaitTimeoutException.forBatch(batchId, options.getTimeout(), batch, null);
            }
            sleep(min(options.getPollInterval(), Duration.ofNanos(remaining)));
        }
    }

    // ---------------------------------------------------------------------------------------
    // Metadata and usage
    // ---------------------------------------------------------------------------------------

    /** {@code POST /metadata}: video metadata without downloading. */
    public Metadata getMetadata(String url) {
        return send("POST", "/metadata", null, urlBody(url), false, Metadata.class);
    }

    /** {@code POST /is-short}: classifies a YouTube URL as a Short, a regular video or a live. */
    public IsShortResult isShort(String url) {
        return send("POST", "/is-short", null, urlBody(url), false, IsShortResult.class);
    }

    /**
     * {@code GET /spotify/show/{id}/hasVideo}: whether a Spotify show has any video episode.
     * A resolved lookup (cache miss) is billed as 1 MiB of transfer.
     *
     * @param showId base62 show ID, for example {@code 11VjrLJfoiNvgjjqov4RWh}
     */
    public SpotifyShowVideo spotifyShowHasVideo(String showId) {
        return send("GET", "/spotify/show/" + segment(showId, "showId") + "/hasVideo", null, null, false,
                SpotifyShowVideo.class);
    }

    /** {@code GET /usage}: usage counters and limits of the API key. */
    public Usage getUsage() {
        return send("GET", "/usage", null, null, false, Usage.class);
    }

    /** API base URL used by this client. */
    public String baseUrl() {
        return baseUrl;
    }

    @Override
    public String toString() {
        return "TornadoClient{baseUrl=" + baseUrl + ", apiKey=" + REDACTED + ", requestTimeout=" + requestTimeout
                + ", maxRetries=" + maxRetries + '}';
    }

    // ---------------------------------------------------------------------------------------
    // HTTP
    // ---------------------------------------------------------------------------------------

    private <T> T send(String method, String path, Map<String, String> query, Object body,
                       boolean createsJobs, Class<T> type) {
        return send(method, path, query, body, createsJobs, type, null);
    }

    /** {@code deadline} ({@link Ticker#nanoTime()}, or {@code null}): no retry starts after it. */
    private <T> T send(String method, String path, Map<String, String> query, Object body,
                       boolean createsJobs, Class<T> type, Long deadline) {
        URI uri = URI.create(baseUrl + path + queryString(query));
        byte[] payload = body == null ? null : toJson(body);
        String label = method + " " + path;
        int attempt = 0;
        while (true) {
            HttpResponse<byte[]> response;
            try {
                response = exchange(buildRequest(method, uri, payload));
            } catch (IOException e) {
                if (!createsJobs && attempt < maxRetries && sleepBeforeRetry(backoff(attempt), deadline)) {
                    attempt++;
                    continue;
                }
                throw connectionError(label, e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TornadoException("Interrupted during " + label, e);
            }

            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return parse(response.body(), type, label);
            }

            TornadoApiException error = apiError(response);
            if (isRetryable(status) && attempt < maxRetries) {
                Duration advice = error.getRetryAfter();
                // Other 5xx, such as a gateway's 504, can follow a job creation that did happen.
                if (!createsJobs || status == 429 || (status == 503 && advice != null)) {
                    Duration wait = advice != null ? advice : backoff(attempt);
                    if (wait.compareTo(maxRetryDelay) <= 0 && sleepBeforeRetry(wait, deadline)) {
                        attempt++;
                        continue;
                    }
                }
            }
            throw error;
        }
    }

    /** {@link HttpRequest#timeout()} stops at the response headers; this also bounds the body. */
    private HttpResponse<byte[]> exchange(HttpRequest request) throws IOException, InterruptedException {
        CompletableFuture<HttpResponse<byte[]>> call =
                http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
        try {
            return call.get(nanos(requestTimeout), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            throw new HttpTimeoutException("response not received in time");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof IOException ? (IOException) cause : new IOException(cause);
        } finally {
            call.cancel(true);
        }
    }

    private HttpRequest buildRequest(String method, URI uri, byte[] payload) {
        HttpRequest.Builder rb = HttpRequest.newBuilder(uri)
                .timeout(requestTimeout)
                .header(API_KEY_HEADER, apiKey)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json");
        if (payload != null) {
            rb.header("Content-Type", "application/json");
            rb.method(method, HttpRequest.BodyPublishers.ofByteArray(payload));
        } else {
            rb.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return rb.build();
    }

    private static boolean isRetryable(int status) {
        return status == 429 || (status >= 500 && status <= 599 && status != 501);
    }

    /** Increasing delay: initial * 2^attempt, capped at maxRetryDelay, plus up to 20% jitter. */
    Duration backoff(int attempt) {
        long base = initialRetryDelay.toMillis();
        long cap = maxRetryDelay.toMillis();
        long delay = base;
        for (int i = 0; i < attempt && delay < cap; i++) {
            delay *= 2;
        }
        delay = Math.min(delay, cap);
        long jitter = delay <= 0 ? 0 : ThreadLocalRandom.current().nextLong(delay / 5 + 1);
        return Duration.ofMillis(Math.min(delay + jitter, cap));
    }

    private <T> T parse(byte[] body, Class<T> type, String label) {
        if (body == null || body.length == 0) {
            throw new TornadoException("Empty response body from " + label);
        }
        try {
            T value = MAPPER.readValue(body, type);
            if (value == null) {
                throw new TornadoException("Null response body from " + label);
            }
            return value;
        } catch (IOException e) {
            throw new TornadoException("Could not parse the response of " + label + ": " + e.getClass().getSimpleName());
        }
    }

    private TornadoApiException apiError(HttpResponse<byte[]> response) {
        int status = response.statusCode();
        String text = redact(response.body() == null ? "" : new String(response.body(), StandardCharsets.UTF_8));
        String errorCode = null;
        String apiMessage = null;
        JsonNode json = null;
        Duration bodyRetryAfter = null;
        String trimmed = text.trim();
        if (!trimmed.isEmpty()) {
            try {
                json = MAPPER.readTree(trimmed);
            } catch (JsonProcessingException e) {
                json = null;
            }
            if (json != null && json.isObject()) {
                errorCode = textOf(json.get("error"));
                apiMessage = textOf(json.get("message"));
                JsonNode ra = json.get("retry_after");
                if (ra != null && ra.isNumber() && ra.asDouble() >= 0) {
                    bodyRetryAfter = Duration.ofMillis(Math.round(ra.asDouble() * 1000));
                }
            } else if (json != null && json.isNull()) {
                // Documented for some 404 responses: a literal JSON null.
                json = null;
            } else {
                // Plain-text rejection (or a bare JSON scalar): keep the text as the message.
                apiMessage = trimmed.length() > MAX_ERROR_TEXT ? trimmed.substring(0, MAX_ERROR_TEXT) + "..." : trimmed;
            }
        }
        Duration retryAfter = parseRetryAfter(response.headers().firstValue("Retry-After").orElse(null));
        if (retryAfter == null) {
            retryAfter = bodyRetryAfter;
        }
        Map<String, List<String>> headers = new LinkedHashMap<>();
        response.headers().map().forEach((k, v) -> headers.put(k.toLowerCase(Locale.ROOT), List.copyOf(v)));
        return TornadoApiException.of(status, errorCode, apiMessage, text, json, retryAfter,
                Collections.unmodifiableMap(headers));
    }

    private static String textOf(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        return node.isValueNode() ? node.asText() : node.toString();
    }

    /** {@code Retry-After}: delay in seconds or an HTTP date. {@code null} when absent or invalid. */
    Duration parseRetryAfter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        try {
            long seconds = Long.parseLong(v);
            return seconds < 0 ? null : Duration.ofSeconds(seconds);
        } catch (NumberFormatException ignored) {
            // fall through to HTTP date
        }
        try {
            Instant at = ZonedDateTime.parse(v, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            Duration d = Duration.between(ticker.now(), at);
            return d.isNegative() ? Duration.ZERO : d;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private TornadoConnectionException connectionError(String label, IOException e) {
        String detail = e.getMessage() == null ? e.getClass().getSimpleName()
                : e.getClass().getSimpleName() + ": " + redact(e.getMessage());
        if (e instanceof HttpTimeoutException) {
            return new TornadoTimeoutException(label + " timed out after " + requestTimeout + " (" + detail + ")", e);
        }
        return new TornadoConnectionException(label + " failed: " + detail, e);
    }

    private String redact(String s) {
        if (s == null || apiKey.isEmpty()) {
            return s;
        }
        return s.replace(apiKey, REDACTED);
    }

    private void sleep(Duration d) {
        try {
            ticker.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TornadoException("Interrupted while waiting", e);
        }
    }

    /** Sleeps {@code wait}, or only until {@code deadline} and returns {@code false} when it comes first. */
    private boolean sleepBeforeRetry(Duration wait, Long deadline) {
        Duration remaining = deadline == null ? null : Duration.ofNanos(deadline - ticker.nanoTime());
        if (remaining == null || wait.compareTo(remaining) < 0) {
            sleep(wait);
            return true;
        }
        if (!remaining.isNegative()) {
            sleep(remaining);
        }
        return false;
    }

    /** {@link Duration#toNanos()} without overflow: about 292 years at most. */
    private static long nanos(Duration d) {
        try {
            return d.toNanos();
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    private static Duration min(Duration a, Duration b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static byte[] toJson(Object body) {
        try {
            return MAPPER.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            throw new TornadoException("Could not serialize the request body: " + e.getClass().getSimpleName());
        }
    }

    private static Map<String, Object> urlBody(String url) {
        Objects.requireNonNull(url, "url");
        if (url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        return Collections.singletonMap("url", url);
    }

    private static String queryString(Map<String, String> query) {
        if (query == null || query.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("?");
        for (Map.Entry<String, String> e : query.entrySet()) {
            if (sb.length() > 1) {
                sb.append('&');
            }
            sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }
        return sb.toString();
    }

    /** Validates an ID and percent-encodes it as one path segment. */
    static String segment(String id, String name) {
        Objects.requireNonNull(id, name);
        if (id.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        if (id.equals(".") || id.equals("..")) {
            // Encoding leaves dots as they are: a proxy could resolve them to another route.
            throw new IllegalArgumentException(name + " is not a valid identifier");
        }
        return encode(id);
    }

    /** RFC 3986 percent-encoding, keeping only unreserved characters. */
    static String encode(String s) {
        StringBuilder sb = new StringBuilder();
        for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '.' || c == '_' || c == '~') {
                sb.append((char) c);
            } else {
                sb.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
                        .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }

    // ---------------------------------------------------------------------------------------
    // Builder
    // ---------------------------------------------------------------------------------------

    /** Builder for {@link TornadoClient}. */
    public static final class Builder {
        private String apiKey;
        private String baseUrl = DEFAULT_BASE_URL;
        private Duration requestTimeout = Duration.ofSeconds(60);
        private Duration connectTimeout = Duration.ofSeconds(10);
        private int maxRetries = 3;
        private Duration initialRetryDelay = Duration.ofMillis(500);
        private Duration maxRetryDelay = Duration.ofSeconds(60);
        private HttpClient httpClient;
        private Ticker ticker = Ticker.SYSTEM;

        private Builder() {
        }

        /** API key sent in the {@code x-api-key} header (required). */
        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        /** Base URL, default {@value TornadoClient#DEFAULT_BASE_URL}. */
        public Builder baseUrl(String baseUrl) {
            Objects.requireNonNull(baseUrl, "baseUrl");
            URI uri = URI.create(baseUrl);
            if (uri.getScheme() == null || uri.getHost() == null
                    || !(uri.getScheme().equalsIgnoreCase("https") || uri.getScheme().equalsIgnoreCase("http"))) {
                throw new IllegalArgumentException("baseUrl must be an absolute http(s) URL");
            }
            String s = baseUrl;
            while (s.endsWith("/")) {
                s = s.substring(0, s.length() - 1);
            }
            this.baseUrl = s;
            return this;
        }

        /** Timeout of each HTTP request, response body included (default 60 seconds). */
        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = positive(requestTimeout, "requestTimeout");
            return this;
        }

        /** Connection timeout of the default HTTP client (default 10 seconds). */
        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = positive(connectTimeout, "connectTimeout");
            return this;
        }

        /** Maximum number of retries after the first attempt (default 3; 0 disables retries). */
        public Builder maxRetries(int maxRetries) {
            if (maxRetries < 0) {
                throw new IllegalArgumentException("maxRetries must not be negative");
            }
            this.maxRetries = maxRetries;
            return this;
        }

        /** First retry delay when the server gave no advice; doubled at each retry (default 500 ms). */
        public Builder initialRetryDelay(Duration initialRetryDelay) {
            this.initialRetryDelay = positive(initialRetryDelay, "initialRetryDelay");
            return this;
        }

        /**
         * Longest wait before a retry (default 60 seconds). A {@code Retry-After} longer than this is
         * not shortened: the SDK throws instead, with {@link TornadoApiException#getRetryAfter()}.
         */
        public Builder maxRetryDelay(Duration maxRetryDelay) {
            this.maxRetryDelay = positive(maxRetryDelay, "maxRetryDelay");
            return this;
        }

        /**
         * Custom {@link HttpClient} (proxy, executor, TLS settings). Configure it not to follow
         * redirects. When set, {@link #connectTimeout(Duration)} is ignored.
         */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
            return this;
        }

        Builder ticker(Ticker ticker) {
            this.ticker = Objects.requireNonNull(ticker, "ticker");
            return this;
        }

        /**
         * @throws IllegalArgumentException when the API key is missing, blank, or holds a character
         *                                  that an HTTP header cannot carry (a line break for example)
         */
        public TornadoClient build() {
            if (apiKey == null || apiKey.isBlank()) {
                throw new IllegalArgumentException("An API key is required");
            }
            try {
                HttpRequest.newBuilder().header(API_KEY_HEADER, apiKey);
            } catch (IllegalArgumentException e) {
                // The JDK message quotes the key: do not keep it, even as a cause.
                throw new IllegalArgumentException("The API key holds a character that an HTTP header cannot carry");
            }
            if (initialRetryDelay.compareTo(maxRetryDelay) > 0) {
                throw new IllegalArgumentException("initialRetryDelay must not exceed maxRetryDelay");
            }
            return new TornadoClient(this);
        }

        @Override
        public String toString() {
            return "TornadoClient.Builder{baseUrl=" + baseUrl + ", apiKey=" + (apiKey == null ? "null" : REDACTED) + '}';
        }

        private static Duration positive(Duration d, String name) {
            Objects.requireNonNull(d, name);
            if (d.isNegative() || d.isZero()) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return d;
        }
    }
}
