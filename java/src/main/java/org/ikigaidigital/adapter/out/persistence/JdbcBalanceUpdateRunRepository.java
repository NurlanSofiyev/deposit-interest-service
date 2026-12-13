package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.application.BalanceUpdateRun;
import org.ikigaidigital.application.NewBalanceUpdateRun;
import org.ikigaidigital.application.port.BalanceUpdateRunRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Repository
class JdbcBalanceUpdateRunRepository implements BalanceUpdateRunRepository {

    private static final String COLUMNS = """
            "id", "idempotencyKey", "requestedAsOfDate", "asOfDate", "depositsProcessed", "correlationId", "executedAt"
            """;

    private final JdbcClient jdbc;

    JdbcBalanceUpdateRunRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<BalanceUpdateRun> insertIfKeyIsNew(NewBalanceUpdateRun run) {
        // If another transaction is inserting the same key, Postgres waits for it: after its commit this insert
        // does nothing; after its rollback this insert proceeds.
        return jdbc.sql("""
                        INSERT INTO "balanceUpdateRuns"
                            ("idempotencyKey", "requestedAsOfDate", "asOfDate", "depositsProcessed", "correlationId", "executedAt")
                        VALUES (:idempotencyKey, :requestedAsOfDate, :asOfDate, :depositsProcessed, :correlationId, :executedAt)
                        ON CONFLICT ("idempotencyKey") DO NOTHING
                        RETURNING """ + COLUMNS)
                .param("idempotencyKey", run.idempotencyKey())
                .param("requestedAsOfDate", run.requestedAsOfDate())
                .param("asOfDate", run.asOfDate())
                .param("depositsProcessed", run.depositsProcessed())
                .param("correlationId", run.correlationId())
                .param("executedAt", OffsetDateTime.ofInstant(run.executedAt(), ZoneOffset.UTC))
                .query(JdbcBalanceUpdateRunRepository::toRun)
                .optional();
    }

    @Override
    public Optional<BalanceUpdateRun> findByIdempotencyKey(String idempotencyKey) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM \"balanceUpdateRuns\" WHERE \"idempotencyKey\" = ?")
                .param(idempotencyKey)
                .query(JdbcBalanceUpdateRunRepository::toRun)
                .optional();
    }

    private static BalanceUpdateRun toRun(ResultSet row, int rowNumber) throws SQLException {
        return new BalanceUpdateRun(
                row.getInt("id"),
                row.getString("idempotencyKey"),
                row.getObject("requestedAsOfDate", LocalDate.class),
                row.getObject("asOfDate", LocalDate.class),
                row.getInt("depositsProcessed"),
                row.getString("correlationId"),
                row.getObject("executedAt", OffsetDateTime.class).toInstant());
    }
}
