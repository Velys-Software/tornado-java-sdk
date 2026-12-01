package io.tornadoapi.sdk.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Inline storage credentials for the {@code storage} field of {@code POST /jobs} (and the body of
 * {@code DELETE /jobs/{id}/file} for jobs created with inline S3-compatible storage).
 *
 * <p>Immutable. Credentials are never printed by {@link #toString()}.
 *
 * <pre>{@code
 * InlineStorage storage = InlineStorage
 *     .s3("https://s3.us-east-1.amazonaws.com", "my-videos", "us-east-1", accessKey, secretKey)
 *     .withFolderPrefix("downloads/");
 * }</pre>
 */
public final class InlineStorage {
    private static final Set<String> CREDENTIAL_FIELDS = Set.of(
            "access_key", "secret_key", "account_key", "sas_token",
            "service_account_json", "access_key_id", "access_key_secret");

    private final Map<String, String> fields;

    private InlineStorage(Map<String, String> fields) {
        this.fields = Collections.unmodifiableMap(fields);
    }

    /**
     * S3-compatible storage (AWS S3, Cloudflare R2, MinIO...).
     *
     * @param endpoint  S3 endpoint URL, for example {@code https://s3.us-east-1.amazonaws.com}
     * @param bucket    bucket name
     * @param region    region, for example {@code us-east-1}, or {@code auto} for R2
     * @param accessKey access key ID
     * @param secretKey secret access key
     */
    public static InlineStorage s3(String endpoint, String bucket, String region, String accessKey, String secretKey) {
        Map<String, String> f = start("s3");
        f.put("endpoint", req(endpoint, "endpoint"));
        f.put("bucket", req(bucket, "bucket"));
        f.put("region", req(region, "region"));
        f.put("access_key", req(accessKey, "accessKey"));
        f.put("secret_key", req(secretKey, "secretKey"));
        return new InlineStorage(f);
    }

    /**
     * Azure Blob Storage. Provide at least one of {@code accountKey} or {@code sasToken} (the other
     * may be {@code null}); when both are present the account key takes precedence on the server.
     */
    public static InlineStorage blob(String accountName, String container, String accountKey, String sasToken) {
        if (accountKey == null && sasToken == null) {
            throw new IllegalArgumentException("Provide at least one of accountKey or sasToken");
        }
        Map<String, String> f = start("blob");
        f.put("account_name", req(accountName, "accountName"));
        f.put("container", req(container, "container"));
        if (accountKey != null) {
            f.put("account_key", accountKey);
        }
        if (sasToken != null) {
            f.put("sas_token", sasToken);
        }
        return new InlineStorage(f);
    }

    /**
     * Google Cloud Storage.
     *
     * @param serviceAccountJson the full service account JSON key, as a string
     */
    public static InlineStorage gcs(String projectId, String bucket, String serviceAccountJson) {
        Map<String, String> f = start("gcs");
        f.put("project_id", req(projectId, "projectId"));
        f.put("bucket", req(bucket, "bucket"));
        f.put("service_account_json", req(serviceAccountJson, "serviceAccountJson"));
        return new InlineStorage(f);
    }

    /**
     * Alibaba Cloud OSS.
     *
     * @param endpoint OSS endpoint, for example {@code https://oss-cn-hangzhou.aliyuncs.com}
     */
    public static InlineStorage oss(String endpoint, String bucket, String accessKeyId, String accessKeySecret) {
        Map<String, String> f = start("oss");
        f.put("endpoint", req(endpoint, "endpoint"));
        f.put("bucket", req(bucket, "bucket"));
        f.put("access_key_id", req(accessKeyId, "accessKeyId"));
        f.put("access_key_secret", req(accessKeySecret, "accessKeySecret"));
        return new InlineStorage(f);
    }

    /** Copy with a {@code folder_prefix}, for example {@code downloads/2024/}. */
    public InlineStorage withFolderPrefix(String folderPrefix) {
        return with("folder_prefix", folderPrefix);
    }

    /** Copy with a {@code base_folder} (top-level folder; the server default is {@code videos}). */
    public InlineStorage withBaseFolder(String baseFolder) {
        return with("base_folder", baseFolder);
    }

    /** Provider tag sent in the {@code provider} field: {@code s3}, {@code blob}, {@code gcs} or {@code oss}. */
    public String provider() {
        return fields.get("provider");
    }

    /** The JSON object sent to the API, credentials included. */
    public Map<String, Object> toPayload() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("InlineStorage{");
        boolean first = true;
        for (Map.Entry<String, String> e : fields.entrySet()) {
            if (!first) {
                sb.append(", ");
            }
            first = false;
            sb.append(e.getKey()).append('=')
                    .append(CREDENTIAL_FIELDS.contains(e.getKey()) ? "[REDACTED]" : e.getValue());
        }
        return sb.append('}').toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof InlineStorage && ((InlineStorage) o).fields.equals(fields);
    }

    @Override
    public int hashCode() {
        return fields.hashCode();
    }

    private InlineStorage with(String key, String value) {
        Map<String, String> f = new LinkedHashMap<>(fields);
        if (value == null) {
            f.remove(key);
        } else {
            f.put(key, value);
        }
        return new InlineStorage(f);
    }

    private static Map<String, String> start(String provider) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("provider", provider);
        return f;
    }

    private static String req(String value, String name) {
        return Objects.requireNonNull(value, name);
    }
}
