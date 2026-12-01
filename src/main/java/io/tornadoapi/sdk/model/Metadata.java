package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code POST /metadata}. Every field can be {@code null} when the source does not
 * expose it. A metadata snapshot does not guarantee that a later download will succeed.
 *
 * @param title          video title
 * @param duration       duration in seconds
 * @param width          width in pixels
 * @param height         height in pixels
 * @param extractor      platform name, for example {@code YouTube}
 * @param uploader       channel or uploader name
 * @param thumbnail      thumbnail URL
 * @param description    video description
 * @param viewCount      number of views
 * @param likeCount      number of likes
 * @param uploadDate     upload date, {@code YYYYMMDD}
 * @param filesizeApprox approximate source size in bytes (an estimate, not a bound on the output)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Metadata(
        @JsonProperty("title") String title,
        @JsonProperty("duration") Double duration,
        @JsonProperty("width") Integer width,
        @JsonProperty("height") Integer height,
        @JsonProperty("extractor") String extractor,
        @JsonProperty("uploader") String uploader,
        @JsonProperty("thumbnail") String thumbnail,
        @JsonProperty("description") String description,
        @JsonProperty("view_count") Long viewCount,
        @JsonProperty("like_count") Long likeCount,
        @JsonProperty("upload_date") String uploadDate,
        @JsonProperty("filesize_approx") Long filesizeApprox) {
}
