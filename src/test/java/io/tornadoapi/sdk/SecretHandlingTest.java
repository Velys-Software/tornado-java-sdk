package io.tornadoapi.sdk;

import io.tornadoapi.sdk.model.CreateJobRequest;
import io.tornadoapi.sdk.model.InlineStorage;
import io.tornadoapi.sdk.model.StorageProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.http.HttpClient;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretHandlingTest {
    private MockServer server;
    private FakeTicker ticker;
    private TornadoClient client;

    @BeforeEach
    void setUp() {
        server = MockServer.start();
        ticker = new FakeTicker();
        client = server.clientBuilder(ticker).build();
    }

    @AfterEach
    void tearDown() {
        server.close();
    }

    @Test
    void clientAndBuilderNeverPrintTheKey() {
        assertFalse(client.toString().contains(MockServer.TEST_KEY));
        assertTrue(client.toString().contains("[REDACTED]"));
        TornadoClient.Builder builder = TornadoClient.builder().apiKey(MockServer.TEST_KEY);
        assertFalse(builder.toString().contains(MockServer.TEST_KEY));
    }

    @Test
    void keyEchoedByServerIsRedactedFromExceptions() {
        String echo = "{\"error\":\"Invalid API Key " + MockServer.TEST_KEY + "\",\"message\":\"key "
                + MockServer.TEST_KEY + " is revoked\"}";
        server.reply(401, echo);

        AuthenticationException e = assertThrows(AuthenticationException.class, () -> client.getUsage());

        assertNoKey(e.getMessage());
        assertNoKey(e.toString());
        assertNoKey(e.getBody());
        assertNoKey(e.getErrorCode());
        assertNoKey(e.getApiMessage());
        assertNoKey(e.getBodyJson().toString());
        assertNoKey(stackTrace(e));
        assertTrue(e.getMessage().contains("[REDACTED]"));
    }

    @Test
    void keyEchoedInPlainTextIsRedacted() {
        server.reply(400, "bad key " + MockServer.TEST_KEY, Map.of("Content-Type", "text/plain"));

        BadRequestException e = assertThrows(BadRequestException.class, () -> client.getUsage());

        assertNoKey(e.getMessage());
        assertEquals("bad key [REDACTED]", e.getApiMessage());
    }

    @Test
    void connectionErrorsDoNotContainTheKey() {
        TornadoClient offline = TornadoClient.builder()
                .apiKey(MockServer.TEST_KEY)
                .baseUrl("http://127.0.0.1:1")
                .maxRetries(0)
                .ticker(ticker)
                .build();

        TornadoConnectionException e = assertThrows(TornadoConnectionException.class, offline::getUsage);

        assertNoKey(e.getMessage());
        assertNoKey(stackTrace(e));
    }

    @Test
    void keyRefusedAsAHeaderValueIsNotPrinted() {
        // A key read from a file often ends with a newline.
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> TornadoClient.builder()
                .apiKey(MockServer.TEST_KEY + "\n").baseUrl(server.baseUrl()).build().getUsage());

        assertNoKey(stackTrace(e));
        assertTrue(server.requests().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = HttpClient.Redirect.class, names = "NEVER", mode = EnumSource.Mode.EXCLUDE)
    void httpClientThatFollowsRedirectsIsRefused(HttpClient.Redirect policy) {
        TornadoClient.Builder builder = server.clientBuilder(ticker)
                .httpClient(HttpClient.newBuilder().followRedirects(policy).build());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, builder::build);

        assertTrue(e.getMessage().contains("Redirect.NEVER"), e.getMessage());
    }

    @Test
    void httpClientThatDoesNotFollowRedirectsIsUsed() {
        server.reply(302, "", Map.of("Location", server.baseUrl() + "/elsewhere"));
        TornadoClient custom = server.clientBuilder(ticker).httpClient(HttpClient.newHttpClient()).build();

        assertEquals(302, assertThrows(TornadoApiException.class, custom::getUsage).getStatusCode());
        assertEquals(1, server.requests().size());
    }

    @Test
    void keyIsOnlySentInTheApiKeyHeader() {
        server.reply(200, "{\"client_name\":\"x\",\"usage_count\":0,\"storage_usage_gb\":0.0}");

        client.getUsage();

        MockServer.Recorded req = server.lastRequest();
        assertEquals(MockServer.TEST_KEY, req.header("x-api-key"));
        assertNoKey(req.path());
        assertNoKey(String.valueOf(req.rawQuery()));
        assertNoKey(req.body());
        req.headers().forEach((name, values) -> {
            if (!name.equalsIgnoreCase("x-api-key")) {
                values.forEach(SecretHandlingTest::assertNoKey);
            }
        });
    }

    @Test
    void userAgentIsSdkSpecific() {
        server.reply(200, "{\"client_name\":\"x\",\"usage_count\":0,\"storage_usage_gb\":0.0}");

        client.getUsage();

        assertEquals("tornado-sdk-java/" + TornadoClient.VERSION, server.lastRequest().header("User-Agent"));
        assertEquals("application/json", server.lastRequest().header("Accept"));
    }

    @Test
    void requestToStringRedactsCookiesAndStorageCredentials() {
        String cookies = ".youtube.com\tTRUE\t/\tTRUE\t0\tSID\tsecret-session-value";
        CreateJobRequest request = CreateJobRequest.builder("https://www.youtube.com/watch?v=x")
                .cookies(cookies)
                .storage(InlineStorage.gcs("my-project", "bucket", "{\"private_key\":\"PRIVATE-KEY-MATERIAL\"}"))
                .build();

        String s = request.toString();

        assertFalse(s.contains("secret-session-value"), s);
        assertFalse(s.contains("PRIVATE-KEY-MATERIAL"), s);
        assertTrue(s.contains("my-project"), s);
        assertEquals(cookies, request.toPayload().get("cookies"));
    }

    @Test
    void inlineStorageToStringRedactsEveryCredential() {
        String[] secrets = {"AK-S3", "SK-S3", "ACCOUNT-KEY", "SAS-TOKEN", "SA-JSON", "OSS-ID", "OSS-SECRET"};
        String all = InlineStorage.s3("https://s3", "b", "us-east-1", "AK-S3", "SK-S3")
                + " " + InlineStorage.blob("acct", "container", "ACCOUNT-KEY", "SAS-TOKEN")
                + " " + InlineStorage.gcs("p", "b", "SA-JSON")
                + " " + InlineStorage.oss("https://oss", "b", "OSS-ID", "OSS-SECRET");
        for (String secret : secrets) {
            assertFalse(all.contains(secret), secret + " leaked in " + all);
        }
        assertThrows(IllegalArgumentException.class, () -> InlineStorage.blob("acct", "c", null, null));
    }

    @Test
    void requestBuilderEnforcesDocumentedExclusions() {
        assertThrows(IllegalArgumentException.class, () -> CreateJobRequest.builder("https://x")
                .storage(InlineStorage.gcs("p", "b", "{}"))
                .storageProvider(StorageProvider.GCS)
                .build());
        assertThrows(IllegalArgumentException.class, () -> CreateJobRequest.builder("https://x")
                .clipStart("10")
                .clips(io.tornadoapi.sdk.model.Clip.of("1", "2"))
                .build());
        assertThrows(IllegalArgumentException.class, () -> CreateJobRequest.builder("https://x")
                .clips(java.util.List.of())
                .build());
        assertThrows(IllegalArgumentException.class, () -> CreateJobRequest.builder(" "));
    }

    private static void assertNoKey(String s) {
        if (s != null) {
            assertFalse(s.contains(MockServer.TEST_KEY), "API key leaked: " + s);
        }
    }

    private static String stackTrace(Throwable t) {
        StringWriter w = new StringWriter();
        t.printStackTrace(new PrintWriter(w));
        return w.toString();
    }
}
