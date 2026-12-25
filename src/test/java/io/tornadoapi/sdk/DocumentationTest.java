package io.tornadoapi.sdk;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.tornadoapi.sdk.model.Batch;
import io.tornadoapi.sdk.model.BulkJobResponse;
import io.tornadoapi.sdk.model.CancelJobResponse;
import io.tornadoapi.sdk.model.CreateJobResponse;
import io.tornadoapi.sdk.model.Job;
import io.tornadoapi.sdk.model.JobList;
import io.tornadoapi.sdk.model.RetryJobResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The SDK, the API documentation and the README say the same thing. */
class DocumentationTest {
    private static final Map<String, List<Class<?>>> RECORDS = Map.of(
            "job", List.of(Job.class),
            "job_list", List.of(JobList.class, Job.class),
            "create", List.of(CreateJobResponse.class),
            "bulk", List.of(BulkJobResponse.class),
            "retry", List.of(RetryJobResponse.class),
            "batch", List.of(Batch.class),
            "cancel", List.of(CancelJobResponse.class));

    @Test
    void everyDocumentedResponseFieldIsRead() throws IOException {
        JsonNode documented;
        try (InputStream in = DocumentationTest.class.getResourceAsStream("/documented_fields.json")) {
            documented = new ObjectMapper().readTree(in);
        }
        Set<String> dropped = new TreeSet<>();
        int sections = 0;
        for (Map.Entry<String, JsonNode> section : documented.properties()) {
            if (!section.getValue().isArray()) {
                continue; // where the list comes from
            }
            sections++;
            Set<String> read = new TreeSet<>();
            RECORDS.get(section.getKey()).forEach(type -> read.addAll(fields(type)));
            section.getValue().forEach(field -> {
                if (!read.contains(field.asText())) {
                    dropped.add(section.getKey() + "." + field.asText());
                }
            });
        }
        assertEquals(RECORDS.size(), sections);
        assertEquals(Set.of(), dropped);
    }

    private static Collection<String> fields(Class<?> record) {
        List<String> names = new ArrayList<>();
        for (var component : record.getRecordComponents()) {
            names.add(component.getAccessor().getAnnotation(JsonProperty.class).value());
        }
        return names;
    }

    @Test
    void versionIsTheSameEverywhere() throws IOException {
        assertTrue(Files.readString(Path.of("pom.xml"))
                .contains("<artifactId>tornado-sdk</artifactId>\n  <version>" + TornadoClient.VERSION + "</version>"));

        List<String> readme = Pattern.compile("\\d+\\.\\d+\\.\\d+").matcher(Files.readString(Path.of("README.md")))
                .results().map(MatchResult::group).toList();
        assertFalse(readme.isEmpty());
        assertEquals(Set.of(TornadoClient.VERSION), Set.copyOf(readme));
    }
}
