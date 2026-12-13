package org.ikigaidigital.adapter.in.web;

import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class GetTimeDepositsApiTest extends ApiTestSupport {

    @Test
    void returnsEveryDepositWithItsWithdrawalsInTheContractShape() throws Exception {
        insertDeposit(2, "premium", "24100.00", LocalDate.of(2023, 11, 1), LocalDate.of(2024, 3, 1));
        insertDeposit(1, "basic", "12000.00", LocalDate.of(2024, 1, 1), null);
        insertWithdrawal(1, 1, "500.00", LocalDate.of(2024, 1, 20));
        insertWithdrawal(2, 1, "250.50", LocalDate.of(2024, 2, 10));

        ResponseEntity<String> response = api.get().uri("/time-deposits").retrieve().toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JSONAssert.assertEquals("""
                [
                  {
                    "id": 1, "planType": "basic", "balance": 12000.00,
                    "openedDate": "2024-01-01", "lastInterestAppliedDate": null,
                    "withdrawals": [
                      { "id": 1, "amount": 500.00, "date": "2024-01-20" },
                      { "id": 2, "amount": 250.50, "date": "2024-02-10" }
                    ]
                  },
                  {
                    "id": 2, "planType": "premium", "balance": 24100.00,
                    "openedDate": "2023-11-01", "lastInterestAppliedDate": "2024-03-01",
                    "withdrawals": []
                  }
                ]
                """, response.getBody(), JSONCompareMode.STRICT);
    }
}
