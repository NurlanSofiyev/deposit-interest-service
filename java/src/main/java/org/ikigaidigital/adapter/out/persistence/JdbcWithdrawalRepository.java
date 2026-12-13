package org.ikigaidigital.adapter.out.persistence;

import org.ikigaidigital.Withdrawal;
import org.ikigaidigital.application.port.WithdrawalRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Repository
class JdbcWithdrawalRepository implements WithdrawalRepository {

    private final JdbcClient jdbc;

    JdbcWithdrawalRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Withdrawal> findAll() {
        return jdbc.sql("""
                        SELECT "id", "timeDepositId", "amount", "date"
                        FROM "withdrawals"
                        ORDER BY "id"
                        """)
                .query(JdbcWithdrawalRepository::toWithdrawal)
                .list();
    }

    private static Withdrawal toWithdrawal(ResultSet row, int rowNumber) throws SQLException {
        return new Withdrawal(
                row.getInt("id"),
                row.getInt("timeDepositId"),
                row.getBigDecimal("amount"),
                row.getObject("date", LocalDate.class));
    }
}
