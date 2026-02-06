package com.bankReconcilation.bank_reconciliation.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "invoices")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    private String id;
    private String userId;
    private String invoiceId;
    private String clientName;
    private LocalDate invoiceDate;
    private LocalDate dueDate;
    private double amount;
    private String status;

    private int confidenceScore;
    private List<String> matchedTransactions = new ArrayList<>();
    private String notes;


}
