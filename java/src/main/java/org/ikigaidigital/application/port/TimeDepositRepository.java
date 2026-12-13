package org.ikigaidigital.application.port;

import org.ikigaidigital.TimeDeposit;

import java.util.List;

public interface TimeDepositRepository {

    List<TimeDeposit> findAll();

    /**
     * Like {@link #findAll()}, but locks every returned deposit until the current transaction ends.
     */
    List<TimeDeposit> findAllForUpdate();

    void saveBalances(List<TimeDeposit> deposits);
}
