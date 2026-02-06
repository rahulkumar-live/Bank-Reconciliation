package com.bankReconcilation.bank_reconciliation.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

@Document(collection = "reconciliation_results")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationResult {

    @Id
    private String id;
    private String userId;
    private Date timestamp;
    private long processingTimeMs;
    private int totalInvoices;
    private int totalTransactions;
    private long matchedInvoicesCount;
    private long matchedTransactionsCount;
    private double matchedInvoicesPercent;
    private double matchedTransactionsPercent;
    private double matchedAmountPercent;
    private double outstandingBalance;
    private double overpaymentCredits;

}
