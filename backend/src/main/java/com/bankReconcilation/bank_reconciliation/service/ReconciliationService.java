package com.bankReconcilation.bank_reconciliation.service;

import com.bankReconcilation.bank_reconciliation.dto.Match;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReconciliationService {

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private BankTransactionRepository bankTransactionRepository;

    @Autowired
    private ReconciliationResultRepository reconciliationResultRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    /**
     * Main reconciliation engine - processes all invoices and transactions
     */
    @Transactional
    public ReconciliationResult reconcile(String userId) {
        long startTime = System.currentTimeMillis();

        List<Invoice> invoices = invoiceRepository.findByUserId(userId);
        List<BankTransaction> transactions = bankTransactionRepository.findByUserId(userId);

        // Separate incoming and outgoing transactions
        List<BankTransaction> incomingTransactions = transactions.stream()
                .filter(t -> "incoming".equalsIgnoreCase(t.getType()))
                .collect(Collectors.toList());

        List<BankTransaction> outgoingTransactions = transactions.stream()
                .filter(t -> "outgoing".equalsIgnoreCase(t.getType()))
                .collect(Collectors.toList());

        // Mark outgoing transactions
        for (BankTransaction transaction : outgoingTransactions) {
            transaction.setStatus("outgoing");
            transaction.setConfidenceScore(100);
            bankTransactionRepository.save(transaction);
        }

        // Track matched transactions to avoid double-matching
        Set<String> matchedTransactionIds = new HashSet<>();
        Map<String, List<Match>> invoiceMatches = new HashMap<>();

        // Rule 1: Exact Match (100% confidence)
        processExactMatches(invoices, incomingTransactions, matchedTransactionIds, invoiceMatches);

        // Rule 2: Fuzzy Match (75-90% confidence)
        processFuzzyMatches(invoices, incomingTransactions, matchedTransactionIds, invoiceMatches);

        // Rule 3: Partial Payment (85% confidence)
        processPartialPayments(invoices, incomingTransactions, matchedTransactionIds, invoiceMatches);

        // Rule 4: Overpayment (80% confidence)
        processOverpayments(invoices, incomingTransactions, matchedTransactionIds, invoiceMatches);

        // Update invoice statuses based on matches
        updateInvoiceStatuses(invoices, invoiceMatches);

        // Mark remaining transactions as unmatched
        markUnmatchedTransactions(incomingTransactions, matchedTransactionIds);

        // Calculate metrics
        long processingTime = System.currentTimeMillis() - startTime;
        ReconciliationResult result = calculateMetrics(userId, invoices, transactions, processingTime);

        reconciliationResultRepository.save(result);

        return result;
    }

    /**
     * Rule 1: Exact Match - Same reference + same amount + same date
     */
    private void processExactMatches(List<Invoice> invoices, List<BankTransaction> transactions,
                                     Set<String> matchedTransactionIds, Map<String, List<Match>> invoiceMatches) {
        for (Invoice invoice : invoices) {
            for (BankTransaction transaction : transactions) {
                if (matchedTransactionIds.contains(transaction.getId())) {
                    continue;
                }

                boolean referenceMatch = invoice.getInvoiceId().equalsIgnoreCase(transaction.getReference());
                boolean amountMatch = Math.abs(invoice.getAmount() - transaction.getAmount()) < 0.01;
                boolean dateMatch = invoice.getInvoiceDate().equals(transaction.getTransactionDate());

                if (referenceMatch && amountMatch && dateMatch) {
                    Match match = new Match(transaction.getId(), transaction.getAmount(), 100, "Exact Match");
                    invoiceMatches.computeIfAbsent(invoice.getId(), k -> new ArrayList<>()).add(match);
                    matchedTransactionIds.add(transaction.getId());

                    transaction.setStatus("matched");
                    transaction.setMatchedInvoiceId(invoice.getInvoiceId());
                    transaction.setConfidenceScore(100);
                    bankTransactionRepository.save(transaction);
                }
            }
        }
    }

    /**
     * Rule 2: Fuzzy Match - Similar description (>85% similarity) + amount match + date within ±2 days
     */
    private void processFuzzyMatches(List<Invoice> invoices, List<BankTransaction> transactions,
                                     Set<String> matchedTransactionIds, Map<String, List<Match>> invoiceMatches) {
        for (Invoice invoice : invoices) {
            // Skip if already exactly matched
            if (invoiceMatches.containsKey(invoice.getId()) &&
                    invoiceMatches.get(invoice.getId()).stream().anyMatch(m -> m.getConfidence() == 100)) {
                continue;
            }

            for (BankTransaction transaction : transactions) {
                if (matchedTransactionIds.contains(transaction.getId())) {
                    continue;
                }

                // Calculate string similarity
                double similarity = calculateSimilarity(
                        invoice.getClientName() + " " + invoice.getInvoiceId(),
                        transaction.getDescription()
                );

                boolean amountMatch = Math.abs(invoice.getAmount() - transaction.getAmount()) < 0.01;
                boolean dateClose = Math.abs(ChronoUnit.DAYS.between(invoice.getInvoiceDate(), transaction.getTransactionDate())) <= 2;

                if (similarity > 0.85 && amountMatch && dateClose) {
                    int confidence = (int) (75 + (similarity - 0.85) * 100); // 75-90%
                    Match match = new Match(transaction.getId(), transaction.getAmount(), confidence, "Fuzzy Match");
                    invoiceMatches.computeIfAbsent(invoice.getId(), k -> new ArrayList<>()).add(match);
                    matchedTransactionIds.add(transaction.getId());

                    transaction.setStatus("matched");
                    transaction.setMatchedInvoiceId(invoice.getInvoiceId());
                    transaction.setConfidenceScore(confidence);
                    bankTransactionRepository.save(transaction);
                }
            }
        }
    }

    /**
     * Rule 3: Partial Payment - One invoice paid across multiple transactions (sum equals invoice)
     */
    private void processPartialPayments(List<Invoice> invoices, List<BankTransaction> transactions,
                                        Set<String> matchedTransactionIds, Map<String, List<Match>> invoiceMatches) {
        for (Invoice invoice : invoices) {
            if (invoiceMatches.containsKey(invoice.getId()) &&
                    invoiceMatches.get(invoice.getId()).stream().anyMatch(m -> m.getConfidence() >= 85)) {
                continue; // Already well-matched
            }

            List<BankTransaction> potentialMatches = new ArrayList<>();
            for (BankTransaction transaction : transactions) {
                if (matchedTransactionIds.contains(transaction.getId())) {
                    continue;
                }

                // Check if description mentions invoice or client
                String searchText = (invoice.getClientName() + " " + invoice.getInvoiceId()).toLowerCase();
                String transDesc = transaction.getDescription().toLowerCase();

                boolean descriptionRelated = Arrays.stream(searchText.split("\\s+"))
                        .anyMatch(word -> word.length() > 3 && transDesc.contains(word));

                if (descriptionRelated && transaction.getAmount() < invoice.getAmount()) {
                    potentialMatches.add(transaction);
                }
            }

            // Try to find combination that sums to invoice amount
            List<BankTransaction> matchingSet = findPartialPaymentSet(invoice.getAmount(), potentialMatches);
            if (!matchingSet.isEmpty()) {
                for (BankTransaction transaction : matchingSet) {
                    Match match = new Match(transaction.getId(), transaction.getAmount(), 85, "Partial Payment");
                    invoiceMatches.computeIfAbsent(invoice.getId(), k -> new ArrayList<>()).add(match);
                    matchedTransactionIds.add(transaction.getId());

                    transaction.setStatus("partially_matched");
                    transaction.setMatchedInvoiceId(invoice.getInvoiceId());
                    transaction.setConfidenceScore(85);
                    bankTransactionRepository.save(transaction);
                }
            }
        }
    }

    /**
     * Rule 4: Overpayment - Payment amount greater than invoice (creates credit)
     */
    private void processOverpayments(List<Invoice> invoices, List<BankTransaction> transactions,
                                     Set<String> matchedTransactionIds, Map<String, List<Match>> invoiceMatches) {
        for (Invoice invoice : invoices) {
            if (invoiceMatches.containsKey(invoice.getId())) {
                continue; // Already matched
            }

            for (BankTransaction transaction : transactions) {
                if (matchedTransactionIds.contains(transaction.getId())) {
                    continue;
                }

                double similarity = calculateSimilarity(
                        invoice.getClientName() + " " + invoice.getInvoiceId(),
                        transaction.getDescription()
                );

                boolean dateClose = Math.abs(ChronoUnit.DAYS.between(invoice.getInvoiceDate(), transaction.getTransactionDate())) <= 3;
                boolean overpaid = transaction.getAmount() > invoice.getAmount() &&
                        transaction.getAmount() < invoice.getAmount() * 1.5; // Within 50% overpayment

                if (similarity > 0.7 && dateClose && overpaid) {
                    Match match = new Match(transaction.getId(), transaction.getAmount(), 80, "Overpayment");
                    invoiceMatches.computeIfAbsent(invoice.getId(), k -> new ArrayList<>()).add(match);
                    matchedTransactionIds.add(transaction.getId());

                    transaction.setStatus("matched");
                    transaction.setMatchedInvoiceId(invoice.getInvoiceId());
                    transaction.setConfidenceScore(80);
                    bankTransactionRepository.save(transaction);
                }
            }
        }
    }

    /**
     * Update invoice statuses based on matched transactions
     */
    private void updateInvoiceStatuses(List<Invoice> invoices, Map<String, List<Match>> invoiceMatches) {
        for (Invoice invoice : invoices) {
            List<Match> matches = invoiceMatches.get(invoice.getId());

            if (matches == null || matches.isEmpty()) {
                invoice.setStatus("unpaid");
                invoice.setConfidenceScore(0);
                invoice.setMatchedTransactions(Collections.emptyList());
            } else {
                double totalPaid = matches.stream().mapToDouble(Match::getAmount).sum();
                int avgConfidence = (int) matches.stream().mapToInt(Match::getConfidence).average().orElse(0);

                if (Math.abs(totalPaid - invoice.getAmount()) < 0.01) {
                    invoice.setStatus("paid");
                } else if (totalPaid < invoice.getAmount()) {
                    invoice.setStatus("partially_paid");
                } else {
                    invoice.setStatus("overpaid");
                }

                invoice.setConfidenceScore(avgConfidence);
                invoice.setMatchedTransactions(matches.stream()
                        .map(Match::getTransactionId)
                        .collect(Collectors.toList()));
            }

            invoiceRepository.save(invoice);
        }
    }

    /**
     * Mark unmatched transactions
     */
    private void markUnmatchedTransactions(List<BankTransaction> transactions, Set<String> matchedTransactionIds) {
        for (BankTransaction transaction : transactions) {
            if (!matchedTransactionIds.contains(transaction.getId()) &&
                    !"outgoing".equals(transaction.getStatus())) {
                transaction.setStatus("unmatched");
                transaction.setConfidenceScore(0);
                bankTransactionRepository.save(transaction);
            }
        }
    }

    /**
     * Calculate Levenshtein distance-based similarity
     */
    private double calculateSimilarity(String s1, String s2) {
        String str1 = s1.toLowerCase().trim();
        String str2 = s2.toLowerCase().trim();

        int maxLen = Math.max(str1.length(), str2.length());
        if (maxLen == 0) return 1.0;

        int distance = levenshteinDistance(str1, str2);
        return 1.0 - ((double) distance / maxLen);
    }

    private int levenshteinDistance(String s1, String s2) {
        int[][] dp = new int[s1.length() + 1][s2.length() + 1];

        for (int i = 0; i <= s1.length(); i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= s2.length(); j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= s1.length(); i++) {
            for (int j = 1; j <= s2.length(); j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
            }
        }

        return dp[s1.length()][s2.length()];
    }

    /**
     * Find subset of transactions that sum to target amount
     */
    private List<BankTransaction> findPartialPaymentSet(double targetAmount, List<BankTransaction> transactions) {
        // Simple greedy approach for subset sum
        List<BankTransaction> result = new ArrayList<>();
        double sum = 0;

        List<BankTransaction> sorted = new ArrayList<>(transactions);
        sorted.sort(Comparator.comparingDouble(BankTransaction::getAmount).reversed());

        for (BankTransaction transaction : sorted) {
            if (sum + transaction.getAmount() <= targetAmount + 0.01) {
                result.add(transaction);
                sum += transaction.getAmount();
                if (Math.abs(sum - targetAmount) < 0.01) {
                    return result;
                }
            }
        }

        return Math.abs(sum - targetAmount) < 0.01 ? result : Collections.emptyList();
    }

    /**
     * Calculate reconciliation metrics
     */
    private ReconciliationResult calculateMetrics(String userId, List<Invoice> invoices,
                                                  List<BankTransaction> transactions, long processingTime) {
        ReconciliationResult result = new ReconciliationResult();
        result.setUserId(userId);
        result.setTimestamp(new Date());
        result.setProcessingTimeMs(processingTime);

        result.setTotalInvoices(invoices.size());
        result.setTotalTransactions(transactions.size());

        long matchedInvoices = invoices.stream().filter(i -> !"unpaid".equals(i.getStatus())).count();
        long matchedTransactions = transactions.stream()
                .filter(t -> "matched".equals(t.getStatus()) || "partially_matched".equals(t.getStatus()))
                .count();

        result.setMatchedInvoicesCount(matchedInvoices);
        result.setMatchedTransactionsCount(matchedTransactions);
        result.setMatchedInvoicesPercent(invoices.isEmpty() ? 0 : (matchedInvoices * 100.0 / invoices.size()));
        result.setMatchedTransactionsPercent(transactions.isEmpty() ? 0 : (matchedTransactions * 100.0 / transactions.size()));

        double totalInvoiceAmount = invoices.stream().mapToDouble(Invoice::getAmount).sum();
        double matchedAmount = invoices.stream()
                .filter(i -> !"unpaid".equals(i.getStatus()))
                .mapToDouble(Invoice::getAmount).sum();

        result.setMatchedAmountPercent(totalInvoiceAmount == 0 ? 0 : (matchedAmount * 100.0 / totalInvoiceAmount));

        double outstanding = invoices.stream()
                .filter(i -> "unpaid".equals(i.getStatus()) || "partially_paid".equals(i.getStatus()))
                .mapToDouble(Invoice::getAmount).sum();

        double overpayment = invoices.stream()
                .filter(i -> "overpaid".equals(i.getStatus()))
                .mapToDouble(i -> {
                    double paid = i.getMatchedTransactions().stream()
                            .mapToDouble(tid -> bankTransactionRepository.findById(tid).map(BankTransaction::getAmount).orElse(0.0))
                            .sum();
                    return paid - i.getAmount();
                })
                .sum();

        result.setOutstandingBalance(outstanding);
        result.setOverpaymentCredits(overpayment);

        return result;
    }

    /**
     * Manual override - link transaction to invoice
     */
    @Transactional
    public void manualLink(String invoiceId, String transactionId, String userId, String reason) {
        Invoice invoice = invoiceRepository.findByInvoiceId(invoiceId)
                .orElseThrow(() -> new RuntimeException("Invoice not found"));
        BankTransaction transaction = bankTransactionRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found"));

        // Store old state for audit
        String oldInvoiceStatus = invoice.getStatus();
        String oldTransactionStatus = transaction.getStatus();

        // Update transaction
        transaction.setStatus("matched");
        transaction.setMatchedInvoiceId(invoice.getInvoiceId());
        transaction.setConfidenceScore(100); // Manual override = 100% confidence
        bankTransactionRepository.save(transaction);

        // Update invoice
        List<String> matches = new ArrayList<>(invoice.getMatchedTransactions());
        if (!matches.contains(transactionId)) {
            matches.add(transactionId);
        }
        invoice.setMatchedTransactions(matches);

        double totalPaid = matches.stream()
                .mapToDouble(tid -> bankTransactionRepository.findById(tid)
                        .map(BankTransaction::getAmount).orElse(0.0))
                .sum();

        if (Math.abs(totalPaid - invoice.getAmount()) < 0.01) {
            invoice.setStatus("paid");
        } else if (totalPaid < invoice.getAmount()) {
            invoice.setStatus("partially_paid");
        } else {
            invoice.setStatus("overpaid");
        }

        invoiceRepository.save(invoice);

        // Create audit log
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setTimestamp(new Date());
        log.setAction("MANUAL_LINK");
        log.setEntityType("INVOICE");
        log.setEntityId(invoiceId);
        log.setBeforeState("Invoice: " + oldInvoiceStatus + ", Transaction: " + oldTransactionStatus);
        log.setAfterState("Invoice: " + invoice.getStatus() + ", Transaction: " + transaction.getStatus());
        log.setReason(reason);
        auditLogRepository.save(log);
    }

    /**
     * Manual override - unlink transaction from invoice
     */
    @Transactional
    public void manualUnlink(String invoiceId, String transactionId, String userId, String reason) {
        Invoice invoice = invoiceRepository.findByInvoiceId(invoiceId)
                .orElseThrow(() -> new RuntimeException("Invoice not found"));
        BankTransaction transaction = bankTransactionRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new RuntimeException("Transaction not found"));

        String oldInvoiceStatus = invoice.getStatus();
        String oldTransactionStatus = transaction.getStatus();

        // Update transaction
        transaction.setStatus("unmatched");
        transaction.setMatchedInvoiceId(null);
        transaction.setConfidenceScore(0);
        bankTransactionRepository.save(transaction);

        // Update invoice
        List<String> matches = new ArrayList<>(invoice.getMatchedTransactions());
        matches.remove(transactionId);
        invoice.setMatchedTransactions(matches);

        if (matches.isEmpty()) {
            invoice.setStatus("unpaid");
        } else {
            double totalPaid = matches.stream()
                    .mapToDouble(tid -> bankTransactionRepository.findById(tid)
                            .map(BankTransaction::getAmount).orElse(0.0))
                    .sum();

            if (totalPaid < invoice.getAmount()) {
                invoice.setStatus("partially_paid");
            } else if (Math.abs(totalPaid - invoice.getAmount()) < 0.01) {
                invoice.setStatus("paid");
            } else {
                invoice.setStatus("overpaid");
            }
        }

        invoiceRepository.save(invoice);

        // Create audit log
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setTimestamp(new Date());
        log.setAction("MANUAL_UNLINK");
        log.setEntityType("INVOICE");
        log.setEntityId(invoiceId);
        log.setBeforeState("Invoice: " + oldInvoiceStatus + ", Transaction: " + oldTransactionStatus);
        log.setAfterState("Invoice: " + invoice.getStatus() + ", Transaction: " + transaction.getStatus());
        log.setReason(reason);
        auditLogRepository.save(log);
    }

}