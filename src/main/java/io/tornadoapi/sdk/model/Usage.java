package io.tornadoapi.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response of {@code GET /usage}. Field presence depends on the key's configuration (see the
 * documentation); absent fields are {@code null}. Delivered-volume counters are not necessarily
 * the invoiced volume.
 *
 * @param clientName              account or client name
 * @param usageCount              number of jobs created
 * @param storageUsageGb          cumulative transferred volume, decimal GB
 * @param storageReservedGb       volume reserved by in-progress jobs, decimal GB
 * @param storageEffectiveUsageGb used + reserved, used for quota enforcement
 * @param billingPeriodStart      billing period start, Unix seconds
 * @param billingPeriodEnd        billing period end, Unix seconds
 * @param currentPeriodUsageGb    whole GB recorded for the first Stripe usage summary
 * @param storageLimitGb          storage limit in GB (limited keys)
 * @param storageLimitBytes       storage limit in bytes (limited keys)
 * @param storageRemainingGb      remaining storage in GB (limited keys)
 * @param billingError            billing lookup error, when it failed
 * @param maxResolutionLimit      maximum resolution allowed for the key, for example {@code 1080}
 * @param maxDurationLimitSeconds maximum video duration allowed for the key
 * @param maxFilesizeLimitBytes   maximum file size per video, bytes
 * @param maxFilesizeLimitMb      maximum file size per video, MiB
 * @param note                    explanation returned to marketplace callers
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Usage(
        @JsonProperty("client_name") String clientName,
        @JsonProperty("usage_count") Long usageCount,
        @JsonProperty("storage_usage_gb") Double storageUsageGb,
        @JsonProperty("storage_reserved_gb") Double storageReservedGb,
        @JsonProperty("storage_effective_usage_gb") Double storageEffectiveUsageGb,
        @JsonProperty("billing_period_start") Long billingPeriodStart,
        @JsonProperty("billing_period_end") Long billingPeriodEnd,
        @JsonProperty("current_period_usage_gb") Long currentPeriodUsageGb,
        @JsonProperty("storage_limit_gb") Double storageLimitGb,
        @JsonProperty("storage_limit_bytes") Long storageLimitBytes,
        @JsonProperty("storage_remaining_gb") Double storageRemainingGb,
        @JsonProperty("billing_error") String billingError,
        @JsonProperty("max_resolution_limit") String maxResolutionLimit,
        @JsonProperty("max_duration_limit_seconds") Long maxDurationLimitSeconds,
        @JsonProperty("max_filesize_limit_bytes") Long maxFilesizeLimitBytes,
        @JsonProperty("max_filesize_limit_mb") Double maxFilesizeLimitMb,
        @JsonProperty("note") String note) {
}
