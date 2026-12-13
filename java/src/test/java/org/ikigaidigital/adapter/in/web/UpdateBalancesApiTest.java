package org.ikigaidigital.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class UpdateBalancesApiTest extends ApiTestSupport {

    private static final LocalDate JAN_1 = LocalDate.of(2024, 1, 1);
    private static final LocalDate MAR_1 = LocalDate.of(2024, 3, 1);

    @Test
    void appliesOneMonthOfInterestAsOfTheGivenDateAndStoresTheNewBalances() throws Exception {
        insertDeposit(1, "basic", "1234567.00", JAN_1, null);
        insertDeposit(2, "premium", "24000.00", LocalDate.of(2024, 1, 25), null);

        ResponseEntity<String> response = updateBalances("run-1", "2024-03-01", "job-42");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().containsKey("Idempotent-Replayed")).isFalse();
        JSONAssert.assertEquals("""
                {"runId": 1, "idempotencyKey": "run-1", "asOfDate": "2024-03-01",
                 "depositsProcessed": 2, "executedAt": "2024-03-01T10:00:00Z"}
                """, response.getBody(), JSONCompareMode.STRICT);
        assertThat(balanceOf(1)).isEqualByComparingTo("1235595.81");
        assertThat(lastInterestAppliedDateOf(1)).isEqualTo(MAR_1);
        assertThat(balanceOf(2)).isEqualByComparingTo("24000.00");
        assertThat(lastInterestAppliedDateOf(2)).isNull();
        assertThat(jdbc.sql("SELECT \"correlationId\" FROM \"balanceUpdateRuns\"").query(String.class).single())
                .isEqualTo("job-42");
    }

    @Test
    void usesTodayWhenNoDateIsGiven() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);

        ResponseEntity<String> response = updateBalances("run-1", null, null);

        assertThat(response.getBody()).contains("\"asOfDate\":\"2024-03-01\"");
        assertThat(balanceOf(1)).isEqualByComparingTo("12010.00");
        assertThat(lastInterestAppliedDateOf(1)).isEqualTo(MAR_1);
    }

    @Test
    void rejectsARequestWithoutAnIdempotencyKey() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);

        ResponseEntity<String> response = updateBalances(null, "2024-03-01", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(balanceOf(1)).isEqualByComparingTo("12000.00");
    }

    @Test
    void replaysARetryWithTheSameKeyWithoutPayingInterestAgain() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);

        ResponseEntity<String> first = updateBalances("run-1", "2024-03-01", null);
        ResponseEntity<String> retry = updateBalances("run-1", "2024-03-01", null);

        assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(retry.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(retry.getBody()).isEqualTo(first.getBody());
        assertThat(balanceOf(1)).isEqualByComparingTo("12010.00");
        assertThat(runCount()).isEqualTo(1);
    }

    @Test
    void rejectsAKeyReusedForADifferentDate() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);
        updateBalances("run-1", "2024-03-01", null);

        ResponseEntity<String> response = updateBalances("run-1", "2024-04-01", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(balanceOf(1)).isEqualByComparingTo("12010.00");
    }

    @Test
    void recognisesARetryWithoutADateEvenWhenItArrivesAfterMidnight() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);
        updateBalances("run-1", null, null);

        clock.setInstant(Instant.parse("2024-03-02T00:00:05Z"));
        ResponseEntity<String> retry = updateBalances("run-1", null, null);

        assertThat(retry.getHeaders().getFirst("Idempotent-Replayed")).isEqualTo("true");
        assertThat(retry.getBody()).contains("\"asOfDate\":\"2024-03-01\"");
        assertThat(balanceOf(1)).isEqualByComparingTo("12010.00");
    }

    @Test
    void paysAnotherMonthForEveryNewKey() {
        insertDeposit(1, "basic", "12000.00", JAN_1, null);

        updateBalances("run-1", "2024-03-01", null);
        updateBalances("run-2", "2024-03-01", null);

        assertThat(balanceOf(1)).isEqualByComparingTo("12020.01");
        assertThat(runCount()).isEqualTo(2);
    }

    @Test
    void concurrentRunsWithDifferentKeysNeverLoseAnUpdate() throws Exception {
        insertManyBasicDeposits(200);

        List<ResponseEntity<String>> responses = updateBalancesInParallel("run-a", "run-b");

        assertThat(responses).allSatisfy(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK));
        assertThat(distinctBalances()).containsExactly(new BigDecimal("12020.01"));
        assertThat(runCount()).isEqualTo(2);
    }

    @Test
    void concurrentRetriesWithTheSameKeyPayOnlyOnce() throws Exception {
        insertManyBasicDeposits(200);

        List<ResponseEntity<String>> responses = updateBalancesInParallel("run-a", "run-a");

        assertThat(responses).allSatisfy(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK));
        assertThat(responses).filteredOn(response -> response.getHeaders().containsKey("Idempotent-Replayed"))
                .hasSize(1);
        assertThat(distinctBalances()).containsExactly(new BigDecimal("12010.00"));
        assertThat(runCount()).isEqualTo(1);
    }

    private ResponseEntity<String> updateBalances(String idempotencyKey, String date, String correlationId) {
        return api.post()
                .uri(uri -> {
                    uri.path("/time-deposits/balance-updates");
                    if (date != null) {
                        uri.queryParam("date", date);
                    }
                    return uri.build();
                })
                .headers(headers -> {
                    if (idempotencyKey != null) {
                        headers.set("Idempotency-Key", idempotencyKey);
                    }
                    if (correlationId != null) {
                        headers.set("X-Correlation-Id", correlationId);
                    }
                })
                .retrieve()
                .toEntity(String.class);
    }

    private List<ResponseEntity<String>> updateBalancesInParallel(String... idempotencyKeys) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(idempotencyKeys.length);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<ResponseEntity<String>>> calls = Arrays.stream(idempotencyKeys)
                    .map(key -> pool.submit(() -> {
                        start.await();
                        return updateBalances(key, "2024-03-01", null);
                    }))
                    .toList();
            start.countDown();
            List<ResponseEntity<String>> responses = new ArrayList<>();
            for (Future<ResponseEntity<String>> call : calls) {
                responses.add(call.get(30, TimeUnit.SECONDS));
            }
            return responses;
        } finally {
            pool.shutdownNow();
        }
    }

    private void insertManyBasicDeposits(int count) {
        jdbc.sql("""
                        INSERT INTO "timeDeposits" ("id", "planType", "balance", "openedDate")
                        SELECT n, 'basic', 12000.00, DATE '2024-01-01' FROM generate_series(1, ?) AS n
                        """)
                .param(count)
                .update();
    }

    private BigDecimal balanceOf(int id) {
        return jdbc.sql("SELECT \"balance\" FROM \"timeDeposits\" WHERE \"id\" = ?").param(id)
                .query(BigDecimal.class).single();
    }

    private LocalDate lastInterestAppliedDateOf(int id) {
        return jdbc.sql("SELECT \"lastInterestAppliedDate\" FROM \"timeDeposits\" WHERE \"id\" = ?").param(id)
                .query((row, rowNumber) -> row.getObject(1, LocalDate.class)).list().get(0);
    }

    private List<BigDecimal> distinctBalances() {
        return jdbc.sql("SELECT DISTINCT \"balance\" FROM \"timeDeposits\"").query(BigDecimal.class).list();
    }

    private int runCount() {
        return jdbc.sql("SELECT COUNT(*) FROM \"balanceUpdateRuns\"").query(Integer.class).single();
    }
}
