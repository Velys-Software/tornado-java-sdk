package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One delivered excerpt of a job created with {@code clips}, in request order.
 *
 * @param clipStart requested start
 * @param clipEnd   requested end
 * @param s3Key     storage object key
 * @param s3Url     signed delivery URL
 * @param fileSize  size in bytes
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClipFile(
        @JsonProperty("clip_start") String clipStart,
        @JsonProperty("clip_end") String clipEnd,
        @JsonProperty("s3_key") String s3Key,
        @JsonProperty("s3_url") String s3Url,
        @JsonProperty("file_size") Long fileSize) {
}
