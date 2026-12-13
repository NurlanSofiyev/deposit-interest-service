package org.ikigaidigital.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdApiTest extends ApiTestSupport {

    private static final String UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

    @Test
    void returnsTheCallersCorrelationId() {
        ResponseEntity<String> response = api.get().uri("/time-deposits")
                .header("X-Correlation-Id", "job-2024-03-01.attempt-1")
                .retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("job-2024-03-01.attempt-1");
    }

    @Test
    void generatesACorrelationIdWhenTheCallerSendsNone() {
        ResponseEntity<String> response = api.get().uri("/time-deposits").retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).matches(UUID_PATTERN);
    }

    @Test
    void replacesACorrelationIdThatIsUnsafeToLog() {
        ResponseEntity<String> response = api.get().uri("/time-deposits")
                .header("X-Correlation-Id", "<script>")
                .retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).matches(UUID_PATTERN);
    }
}
