# Changelog

## 0.2.0

Changes that can require an edit in your code:

- `TornadoClient.builder().httpClient(...)` refuses, in `build()`, an `HttpClient` that follows redirects: it would send the API key to another host. Use `HttpClient.Redirect.NEVER`, the JDK default.
- An API key that an HTTP header cannot carry (a line break for example) is refused in `build()`.
- `Job`, `CreateJobResponse`, `BulkJobResponse`, `RetryJobResponse` and `WebhookEvent` have new components. Their former constructors still exist, but Java 21 record patterns on these types must be updated.

Fixed:

- `requestTimeout` covers the whole response, body included. A response that stops halfway no longer blocks the call.
- `waitForJob` and `waitForBatch` respect their maximum wait, requests and retries included (1 second more at most, for the last request).
- A job creation is not sent again after a 500, 502 or 504, even with a `Retry-After`. When a confirmed creation loses its answer, the exception says that the job exists.
- `cancelJob` no longer reports a failure when a retry finds the job already cancelled by its own first attempt. `deleteJobFile` reports the first failure in the same situation.
- The API key no longer appears in the exception raised for an invalid key.

Added:

- `BulkJobResponse.rejectedJobs()`: positions of the items to submit again.
- `Job.contentNotice()`, `webhookAttempts()` and `webhookLastError()`.
- `reencodingNotice()` on every creation response.
- `WebhookEvent.contentNotice()`, `reencodingNotice()` and `channel()`.

## 0.1.0

First version.
