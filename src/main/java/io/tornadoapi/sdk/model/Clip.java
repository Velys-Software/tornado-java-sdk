package io.tornadoapi.sdk.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One excerpt of the {@code clips} array of {@code POST /jobs}: each clip becomes a separate file
 * delivered by the same job.
 *
 * @param clipStart start timestamp: seconds, {@code MM:SS} or {@code HH:MM:SS}
 * @param clipEnd   end timestamp, greater than {@code clipStart}
 */
public record Clip(String clipStart, String clipEnd) {
    public Clip {
        Objects.requireNonNull(clipStart, "clipStart");
        Objects.requireNonNull(clipEnd, "clipEnd");
    }

    /** Shorthand for {@code new Clip(clipStart, clipEnd)}. */
    public static Clip of(String clipStart, String clipEnd) {
        return new Clip(clipStart, clipEnd);
    }

    Map<String, Object> toPayload() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clip_start", clipStart);
        m.put("clip_end", clipEnd);
        return m;
    }
}
