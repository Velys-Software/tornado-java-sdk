package io.tornadoapi.sdk.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One item of {@code POST /jobs/bulk}.
 *
 * @param url      video URL
 * @param filename optional file name without extension; {@code null} uses the video title
 */
public record BulkJobItem(String url, String filename) {
    public BulkJobItem {
        Objects.requireNonNull(url, "url");
        if (url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
    }

    public static BulkJobItem of(String url) {
        return new BulkJobItem(url, null);
    }

    public static BulkJobItem of(String url, String filename) {
        return new BulkJobItem(url, filename);
    }

    Map<String, Object> toPayload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("url", url);
        if (filename != null) {
            m.put("filename", filename);
        }
        return m;
    }
}
