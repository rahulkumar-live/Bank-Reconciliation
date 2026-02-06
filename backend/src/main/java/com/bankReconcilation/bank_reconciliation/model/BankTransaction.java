package com.bankReconcilation.bank_reconciliation.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;

@Document(collection = "bank_transactions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BankTransaction {

    @Id
    private String id;
    private String userId;
    private String transactionId;
    private LocalDate transactionDate;
    private String description;
    private double amount;
    private String reference;
    private String type;

    private String status; // matched, partially_matched, unmatched, outgoing
    private String matchedInvoiceId;
    private int confidenceScore;

}
