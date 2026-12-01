package io.tornadoapi.sdk.model;

/**
 * A saved storage destination, selected by provider with the {@code storage_provider} field of
 * {@code POST /jobs}.
 */
public enum StorageProvider {
    /** S3-compatible storage (AWS S3, Cloudflare R2, MinIO...). */
    S3("s3"),
    /** Azure Blob Storage. */
    BLOB("blob"),
    /** Google Cloud Storage. */
    GCS("gcs"),
    /** Alibaba Cloud OSS. */
    OSS("oss");

    private final String apiValue;

    StorageProvider(String apiValue) {
        this.apiValue = apiValue;
    }

    /** Value sent to the API, for example {@code "gcs"}. */
    public String apiValue() {
        return apiValue;
    }
}
