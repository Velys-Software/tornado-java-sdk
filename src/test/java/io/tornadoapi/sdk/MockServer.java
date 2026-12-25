package io.tornadoapi.sdk;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local HTTP server that plays scripted replies in order and records every request.
 * No call ever leaves the machine.
 */
final class MockServer implements AutoCloseable {
    /** Fake key used by tests: not a real credential. */
    static final String TEST_KEY = "tk_test_SDKJAVA_not_a_real_key_42";

    /** {@code delayMillis} comes before the reply or, when {@code cut}, between its partial body and the closing. */
    record Reply(int status, String body, Map<String, String> headers, long delayMillis, boolean cut) {
    }

    record Recorded(String method, String path, String rawQuery, Map<String, List<String>> headers, String body) {
        String header(String name) {
            List<String> v = headers.get(name);
            return v == null || v.isEmpty() ? null : v.get(0);
        }
    }

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Deque<Reply> replies = new ArrayDeque<>();
    private final List<Recorded> requests = Collections.synchronizedList(new ArrayList<>());

    private MockServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::handle);
        server.setExecutor(executor);
        server.start();
    }

    static MockServer start() {
        try {
            return new MockServer();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    MockServer reply(int status, String body) {
        return reply(status, body, Map.of(), 0);
    }

    MockServer reply(int status, String body, Map<String, String> headers) {
        return reply(status, body, headers, 0);
    }

    synchronized MockServer reply(int status, String body, Map<String, String> headers, long delayMillis) {
        replies.addLast(new Reply(status, body, headers, delayMillis, false));
        return this;
    }

    /** Sends the status and the start of a body, stays silent for {@code stallMillis}, then closes the connection. */
    synchronized MockServer replyCut(int status, long stallMillis) {
        replies.addLast(new Reply(status, "{\"id\":", Map.of(), stallMillis, true));
        return this;
    }

    List<Recorded> requests() {
        synchronized (requests) {
            return List.copyOf(requests);
        }
    }

    Recorded lastRequest() {
        List<Recorded> all = requests();
        return all.get(all.size() - 1);
    }

    /** Client builder pointed at this server, with a fake time source and the fake key. */
    TornadoClient.Builder clientBuilder(FakeTicker ticker) {
        return TornadoClient.builder()
                .apiKey(TEST_KEY)
                .baseUrl(baseUrl())
                .requestTimeout(java.time.Duration.ofSeconds(10))
                .ticker(ticker);
    }

    private synchronized Reply nextReply() {
        return replies.pollFirst();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            respond(exchange);
        } finally {
            exchange.close();
        }
    }

    private void respond(HttpExchange exchange) throws IOException {
        byte[] in;
        try (InputStream is = exchange.getRequestBody()) {
            in = is.readAllBytes();
        }
        Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        exchange.getRequestHeaders().forEach((k, v) -> headers.put(k, List.copyOf(v)));
        requests.add(new Recorded(exchange.getRequestMethod(), exchange.getRequestURI().getRawPath(),
                exchange.getRequestURI().getRawQuery(), headers, new String(in, StandardCharsets.UTF_8)));

        Reply reply = nextReply();
        if (reply == null) {
            reply = new Reply(599, "{\"error\":\"no scripted reply\"}", Map.of(), 0, false);
        }
        if (!reply.cut() && !pause(reply.delayMillis())) {
            return;
        }
        Map<String, String> out = new LinkedHashMap<>();
        if (reply.body() != null && !reply.body().isEmpty()) {
            out.put("Content-Type", "application/json");
        }
        out.putAll(reply.headers());
        out.forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
        byte[] body = reply.body() == null ? new byte[0] : reply.body().getBytes(StandardCharsets.UTF_8);
        if (reply.cut()) {
            exchange.sendResponseHeaders(reply.status(), body.length + 100);
            exchange.getResponseBody().write(body);
            exchange.getResponseBody().flush();
            pause(reply.delayMillis());
            return;
        }
        exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        }
    }

    /** {@code false} when the server closes meanwhile. */
    private static boolean pause(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
