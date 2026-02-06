package com.bankReconcilation.bank_reconciliation.service;


import com.bankReconcilation.bank_reconciliation.model.BankTransaction;
import com.bankReconcilation.bank_reconciliation.model.Invoice;
import com.bankReconcilation.bank_reconciliation.repository.BankTransactionRepository;
import com.bankReconcilation.bank_reconciliation.repository.InvoiceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

@Service
public class FileUploadService {

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private BankTransactionRepository bankTransactionRepository;

    private static final DateTimeFormatter[] DATE_FORMATTERS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("M/d/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy")
    };

    /**
     * Parse and upload internal ledger CSV
     */
    public UploadResult uploadInternalLedger(MultipartFile file, String userId) throws Exception {
        List<String> warnings = new ArrayList<>();
        int successCount = 0;
        int errorCount = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
            String line;
            boolean isHeader = true;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                if (isHeader) {
                    isHeader = false;
                    continue;
                }
                // Skip empty lines
                if (line.trim().isEmpty()) {
                    continue;
                }

                try {
                    String[] parts = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1); // Handle quoted commas

                    if (parts.length < 5) {
                        warnings.add("Line " + lineNumber + ": Insufficient columns (expected 6), skipping");
                        errorCount++;
                        continue;
                    }

                    String invoiceId = cleanField(parts[0]);
                    String clientName = cleanField(parts[1]);
                    String amountStr = cleanField(parts[4]);
                    String invoiceDateStr = cleanField(parts[2]);

                    // Validate required fields
                    if (invoiceId.isEmpty() || clientName.isEmpty() || amountStr.isEmpty() || invoiceDateStr.isEmpty()) {
                        warnings.add("Line " + lineNumber + ": Missing required fields, skipping");
                        errorCount++;
                        continue;
                    }

                    // Parse amount
                    double amount;
                    try {
                        amount = Double.parseDouble(amountStr.replace("$", "").replace(",", "").trim());
                    } catch (NumberFormatException e) {
                        warnings.add("Line " + lineNumber + ": Invalid amount format '" + amountStr + "', skipping");
                        errorCount++;
                        continue;
                    }

                    // Parse date
                    LocalDate date = parseDate(invoiceDateStr);
                    if (date == null) {
                        warnings.add("Line " + lineNumber + ": Invalid date format '" + invoiceDateStr + "', skipping");
                        errorCount++;
                        continue;
                    }

                    // Create and save invoice
                    Invoice invoice = Invoice.builder()
                            .userId(userId)
                            .invoiceId(invoiceId)
                            .clientName(clientName)
                            .invoiceDate(date)
                            .amount(amount)
                            .status("unpaid")
                            .confidenceScore(0)
                            .matchedTransactions(new ArrayList<>())
                            .build();
                    invoiceRepository.save(invoice);
                    successCount++;

                } catch (Exception e) {
                    warnings.add("Line " + lineNumber + ": Error parsing line - " + e.getMessage());
                    errorCount++;
                }
            }
        }

        return new UploadResult(successCount, errorCount, warnings);
    }

    /**
     * Parse and upload bank statement CSV
     */
    public UploadResult uploadBankStatement(MultipartFile file, String userId) throws Exception {
        List<String> warnings = new ArrayList<>();
        int successCount = 0;
        int errorCount = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
            String line;
            boolean isHeader = true;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;

                if (isHeader) {
                    isHeader = false;
                    continue;
                }

                // Skip empty lines
                if (line.trim().isEmpty()) {
                    continue;
                }

                try {
                    String[] parts = line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1);

                    if (parts.length < 6) {
                        warnings.add("Line " + lineNumber + ": Insufficient columns (expected 6), skipping");
                        errorCount++;
                        continue;
                    }

                    String transactionId = cleanField(parts[0]);
                    String dateStr = cleanField(parts[1]);
                    String description = cleanField(parts[2]);
                    String amountStr = cleanField(parts[3]);
                    String reference = cleanField(parts[4]);
                    String type = cleanField(parts[5]);

                    // Validate required fields
                    if (transactionId.isEmpty() || dateStr.isEmpty() || description.isEmpty() ||
                            amountStr.isEmpty() || type.isEmpty()) {
                        warnings.add("Line " + lineNumber + ": Missing required fields, skipping");
                        errorCount++;
                        continue;
                    }

                    // Validate type
                    if (!type.equalsIgnoreCase("incoming") && !type.equalsIgnoreCase("outgoing")) {
                        warnings.add("Line " + lineNumber + ": Invalid type '" + type + "' (must be 'incoming' or 'outgoing'), skipping");
                        errorCount++;
                        continue;
                    }

                    // Parse amount
                    double amount;
                    try {
                        amount = Math.abs(Double.parseDouble(amountStr.replace("$", "").replace(",", "").trim()));
                    } catch (NumberFormatException e) {
                        warnings.add("Line " + lineNumber + ": Invalid amount format '" + amountStr + "', skipping");
                        errorCount++;
                        continue;
                    }

                    // Parse date
                    LocalDate date = parseDate(dateStr);
                    if (date == null) {
                        warnings.add("Line " + lineNumber + ": Invalid date format '" + dateStr + "', skipping");
                        errorCount++;
                        continue;
                    }

                    // Create and save transaction
                    BankTransaction transaction = BankTransaction.builder()
                            .userId(userId)
                            .transactionId(transactionId)
                            .transactionDate(date)
                            .description(description)
                            .amount(amount)
                            .reference(reference)
                            .type(type)
                            .status("unmatched")
                            .confidenceScore(0)
                            .build();
                    bankTransactionRepository.save(transaction);

                    successCount++;

                } catch (Exception e) {
                    warnings.add("Line " + lineNumber + ": Error parsing line - " + e.getMessage());
                    errorCount++;
                }
            }
        }

        return new UploadResult(successCount, errorCount, warnings);
    }

    private String cleanField(String field) {
        if (field == null) return "";
        return field.trim().replaceAll("^\"|\"$", "");
    }

    private LocalDate parseDate(String dateStr) {
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(dateStr, formatter);
            } catch (DateTimeParseException e) {
                // Try next formatter
            }
        }
        return null;
    }

    public static class UploadResult {
        private int successCount;
        private int errorCount;
        private List<String> warnings;

        public UploadResult(int successCount, int errorCount, List<String> warnings) {
            this.successCount = successCount;
            this.errorCount = errorCount;
            this.warnings = warnings;
        }

        public int getSuccessCount() {
            return successCount;
        }

        public int getErrorCount() {
            return errorCount;
        }

        public List<String> getWarnings() {
            return warnings;
        }
    }

}
