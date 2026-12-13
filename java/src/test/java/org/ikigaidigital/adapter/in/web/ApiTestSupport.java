package org.ikigaidigital.adapter.in.web;

import org.ikigaidigital.bootstrap.TimeDepositApplication;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Runs the whole service over HTTP against a real Postgres started by Testcontainers. Each test starts from empty
 * tables and inserts the rows it needs; the demo seed data is not loaded.
 */
@SpringBootTest(classes = TimeDepositApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.flyway.locations=classpath:db/migration")
@Import(IntegrationTestConfiguration.class)
abstract class ApiTestSupport {

    @LocalServerPort
    private int port;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected MutableClock clock;

    protected RestClient api;

    @BeforeEach
    void startFromEmptyTables() {
        api = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> { })
                .build();
        jdbc.sql("TRUNCATE \"withdrawals\", \"timeDeposits\", \"balanceUpdateRuns\" RESTART IDENTITY CASCADE").update();
        clock.setInstant(IntegrationTestConfiguration.NOW);
    }

    protected void insertDeposit(int id, String planType, String balance, LocalDate openedDate,
                                 LocalDate lastInterestAppliedDate) {
        jdbc.sql("""
                        INSERT INTO "timeDeposits" ("id", "planType", "balance", "openedDate", "lastInterestAppliedDate")
                        VALUES (?, ?, ?, ?, ?)
                        """)
                .params(id, planType, new BigDecimal(balance), openedDate, lastInterestAppliedDate)
                .update();
    }

    protected void insertWithdrawal(int id, int timeDepositId, String amount, LocalDate date) {
        jdbc.sql("INSERT INTO \"withdrawals\" (\"id\", \"timeDepositId\", \"amount\", \"date\") VALUES (?, ?, ?, ?)")
                .params(id, timeDepositId, new BigDecimal(amount), date)
                .update();
    }
}
