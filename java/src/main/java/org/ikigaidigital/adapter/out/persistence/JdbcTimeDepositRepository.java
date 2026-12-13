package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.TimeDeposit;
import org.ikigaidigital.application.port.TimeDepositRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Repository
class JdbcTimeDepositRepository implements TimeDepositRepository {

    private static final String SELECT_ALL_ORDERED_BY_ID = """
            SELECT "id", "planType", "balance", "openedDate", "lastInterestAppliedDate"
            FROM "timeDeposits"
            ORDER BY "id"
            """;

    private final JdbcClient jdbc;

    JdbcTimeDepositRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<TimeDeposit> findAll() {
        return jdbc.sql(SELECT_ALL_ORDERED_BY_ID).query(JdbcTimeDepositRepository::toTimeDeposit).list();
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
