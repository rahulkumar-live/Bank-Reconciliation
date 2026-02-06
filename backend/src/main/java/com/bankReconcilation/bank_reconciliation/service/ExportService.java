package com.bankReconcilation.bank_reconciliation.service;

import com.bankReconcilation.bank_reconciliation.model.AuditLog;
import com.bankReconcilation.bank_reconciliation.model.BankTransaction;
import com.bankReconcilation.bank_reconciliation.model.Invoice;
import com.bankReconcilation.bank_reconciliation.model.ReconciliationResult;
import com.bankReconcilation.bank_reconciliation.repository.AuditLogRepository;
import com.bankReconcilation.bank_reconciliation.repository.BankTransactionRepository;
import com.bankReconcilation.bank_reconciliation.repository.InvoiceRepository;
import com.bankReconcilation.bank_reconciliation.repository.ReconciliationResultRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class ExportService {

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private BankTransactionRepository bankTransactionRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ReconciliationResultRepository reconciliationResultRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * Export reconciliation report as CSV
     */
    public byte[] exportReconciliationReport(String userId) throws Exception {
        List<Invoice> invoices = invoiceRepository.findByUserId(userId);
        List<BankTransaction> transactions = bankTransactionRepository.findByUserId(userId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(baos);

        // Write invoice section
        writer.println("INVOICES");
        writer.println("Invoice ID,Client Name,Amount,Date,Status,Confidence Score,Matched Transactions Count");

        for (Invoice invoice : invoices) {
            writer.printf("%s,%s,%.2f,%s,%s,%d,%d%n",
                    escapeCsv(invoice.getInvoiceId()),
                    escapeCsv(invoice.getClientName()),
                    invoice.getAmount(),
                    invoice.getInvoiceDate().format(DATE_FORMATTER),
                    invoice.getStatus(),
                    invoice.getConfidenceScore(),
                    invoice.getMatchedTransactions().size()
            );
        }

        writer.println();
        writer.println("BANK TRANSACTIONS");
        writer.println("Transaction ID,Date,Description,Amount,Type,Status,Matched Invoice,Confidence Score");

        for (BankTransaction transaction : transactions) {
            writer.printf("%s,%s,%s,%.2f,%s,%s,%s,%d%n",
                    escapeCsv(transaction.getTransactionId()),
                    transaction.getTransactionDate().format(DATE_FORMATTER),
                    escapeCsv(transaction.getDescription()),
                    transaction.getAmount(),
                    transaction.getType(),
                    transaction.getStatus(),
                    transaction.getMatchedInvoiceId() != null ? transaction.getMatchedInvoiceId() : "",
                    transaction.getConfidenceScore()
            );
        }

        writer.flush();
        return baos.toByteArray();
    }

    /**
     * Export exception report (unmatched items) as CSV
     */
    public byte[] exportExceptionReport(String userId) throws Exception {
        List<Invoice> unpaidInvoices = invoiceRepository.findByUserIdAndStatus(userId, "unpaid");
        List<BankTransaction> unmatchedTransactions = bankTransactionRepository.findByUserIdAndStatus(userId, "unmatched");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(baos);

        writer.println("UNMATCHED INVOICES");
        writer.println("Invoice ID,Client Name,Amount,Date,Days Outstanding");

        java.time.LocalDate today = java.time.LocalDate.now();
        for (Invoice invoice : unpaidInvoices) {
            long daysOutstanding = java.time.temporal.ChronoUnit.DAYS.between(invoice.getInvoiceDate(), today);
            writer.printf("%s,%s,%.2f,%s,%d%n",
                    escapeCsv(invoice.getInvoiceId()),
                    escapeCsv(invoice.getClientName()),
                    invoice.getAmount(),
                    invoice.getInvoiceDate().format(DATE_FORMATTER),
                    daysOutstanding
            );
        }

        writer.println();
        writer.println("UNMATCHED TRANSACTIONS");
        writer.println("Transaction ID,Date,Description,Amount,Type");

        for (BankTransaction transaction : unmatchedTransactions) {
            writer.printf("%s,%s,%s,%.2f,%s%n",
                    escapeCsv(transaction.getTransactionId()),
                    transaction.getTransactionDate().format(DATE_FORMATTER),
                    escapeCsv(transaction.getDescription()),
                    transaction.getAmount(),
                    transaction.getType()
            );
        }

        writer.flush();
        return baos.toByteArray();
    }

    /**
     * Export audit log as CSV
     */
    public byte[] exportAuditLog(String userId) throws Exception {
        List<AuditLog> logs = auditLogRepository.findByUserIdOrderByTimestampDesc(userId);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(baos);

        writer.println("Timestamp,User ID,Action,Entity Type,Entity ID,Before State,After State,Reason");

        DateTimeFormatter timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (AuditLog log : logs) {
            writer.printf("%s,%s,%s,%s,%s,%s,%s,%s%n",
                    new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(log.getTimestamp()),
                    escapeCsv(log.getUserId()),
                    escapeCsv(log.getAction()),
                    escapeCsv(log.getEntityType()),
                    escapeCsv(log.getEntityId()),
                    escapeCsv(log.getBeforeState()),
                    escapeCsv(log.getAfterState()),
                    escapeCsv(log.getReason() != null ? log.getReason() : "")
            );
        }

        writer.flush();
        return baos.toByteArray();
    }

    /**
     * Export summary report as text (can be converted to PDF)
     */
    public byte[] exportSummaryReport(String userId) throws Exception {
        List<ReconciliationResult> results = reconciliationResultRepository.findByUserIdOrderByTimestampDesc(userId);

        if (results.isEmpty()) {
            throw new Exception("No reconciliation results found");
        }

        ReconciliationResult latestResult = results.get(0);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(baos);

        writer.println("BANK RECONCILIATION SUMMARY REPORT");
        writer.println("=" .repeat(60));
        writer.println();
        writer.println("Generated: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()));
        writer.println("Reconciliation Date: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(latestResult.getTimestamp()));
        writer.println();

        writer.println("KEY METRICS");
        writer.println("-".repeat(60));
        writer.printf("Total Invoices Processed: %d%n", latestResult.getTotalInvoices());
        writer.printf("Total Transactions Processed: %d%n", latestResult.getTotalTransactions());
        writer.printf("Processing Time: %d ms%n", latestResult.getProcessingTimeMs());
        writer.println();

        writer.println("MATCHING STATISTICS");
        writer.println("-".repeat(60));
        writer.printf("Matched Invoices: %d (%.1f%%)%n",
                latestResult.getMatchedInvoicesCount(),
                latestResult.getMatchedInvoicesPercent());
        writer.printf("Matched Transactions: %d (%.1f%%)%n",
                latestResult.getMatchedTransactionsCount(),
                latestResult.getMatchedTransactionsPercent());
        writer.printf("Matched by Amount: %.1f%%%n", latestResult.getMatchedAmountPercent());
        writer.println();

        writer.println("FINANCIAL SUMMARY");
        writer.println("-".repeat(60));
        writer.printf("Outstanding Balance: $%.2f%n", latestResult.getOutstandingBalance());
        writer.printf("Overpayment Credits: $%.2f%n", latestResult.getOverpaymentCredits());
        writer.println();

        // Status breakdown
        writer.println("INVOICE STATUS BREAKDOWN");
        writer.println("-".repeat(60));
        List<Invoice> invoices = invoiceRepository.findByUserId(userId);
        long paid = invoices.stream().filter(i -> "paid".equals(i.getStatus())).count();
        long partiallyPaid = invoices.stream().filter(i -> "partially_paid".equals(i.getStatus())).count();
        long unpaid = invoices.stream().filter(i -> "unpaid".equals(i.getStatus())).count();
        long overpaid = invoices.stream().filter(i -> "overpaid".equals(i.getStatus())).count();

        writer.printf("Paid: %d%n", paid);
        writer.printf("Partially Paid: %d%n", partiallyPaid);
        writer.printf("Unpaid: %d%n", unpaid);
        writer.printf("Overpaid: %d%n", overpaid);
        writer.println();

        writer.println("=" .repeat(60));
        writer.println("End of Report");

        writer.flush();
        return baos.toByteArray();
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

}
