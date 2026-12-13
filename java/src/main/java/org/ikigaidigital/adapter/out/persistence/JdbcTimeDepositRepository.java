package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.Money;
import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.application.port.TimeDepositRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;

@Repository
class JdbcTimeDepositRepository implements TimeDepositRepository {

    private static final String SELECT_ALL_ORDERED_BY_ID = """
            SELECT "id", "planType", "balance", "openedDate", "lastInterestAppliedDate"
            FROM "timeDeposits"
            ORDER BY "id"
            """;
    private static final int BATCH_SIZE = 500;

    private final JdbcClient jdbc;
    private final JdbcTemplate jdbcTemplate;

    JdbcTimeDepositRepository(JdbcClient jdbc, JdbcTemplate jdbcTemplate) {
        this.jdbc = jdbc;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<TimeDeposit> findAll() {
        return jdbc.sql(SELECT_ALL_ORDERED_BY_ID).query(JdbcTimeDepositRepository::toTimeDeposit).list();
    }

    @Override
    public List<TimeDeposit> findAllForUpdate() {
        // Ordered by id, so concurrent transactions lock rows in the same order and cannot deadlock.
        return jdbc.sql(SELECT_ALL_ORDERED_BY_ID + "FOR UPDATE")
                .query(JdbcTimeDepositRepository::toTimeDeposit)
                .list();
    }

    @Override
    public void saveBalances(List<TimeDeposit> deposits) {
        jdbcTemplate.batchUpdate(
                "UPDATE \"timeDeposits\" SET \"balance\" = ?, \"lastInterestAppliedDate\" = ? WHERE \"id\" = ?",
                deposits, BATCH_SIZE, (statement, deposit) -> {
                    statement.setBigDecimal(1, Money.toTwoDecimals(deposit.getBalance()));
                    statement.setObject(2, deposit.getLastInterestAppliedDate(), Types.DATE);
                    statement.setInt(3, deposit.getId());
                });
    }

    private static TimeDeposit toTimeDeposit(ResultSet row, int rowNumber) throws SQLException {
        return new TimeDeposit(
                row.getInt("id"),
                row.getString("planType"),
                row.getBigDecimal("balance").doubleValue(),
                row.getObject("openedDate", LocalDate.class),
                row.getObject("lastInterestAppliedDate", LocalDate.class));
    }
}
