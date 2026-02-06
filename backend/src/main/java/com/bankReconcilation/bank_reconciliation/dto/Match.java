package com.bankReconcilation.bank_reconciliation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Match {

    private String transactionId;
    private double amount;
    private int confidence;
    private String matchType;

}
