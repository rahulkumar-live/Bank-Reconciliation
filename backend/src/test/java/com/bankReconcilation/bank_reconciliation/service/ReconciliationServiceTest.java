package com.bankReconcilation.bank_reconciliation.service;

import com.bankReconcilation.bank_reconciliation.model.*;
import com.bankReconcilation.bank_reconciliation.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReconciliationServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private BankTransactionRepository bankTransactionRepository;

    @Mock
    private ReconciliationResultRepository reconciliationResultRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private ReconciliationService reconciliationService;

    private static final String USER_ID = "user123";

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    /* =========================
       HELPER BUILDERS
    ========================= */

    private Invoice invoice(String id, String invId, double amount) {
        Invoice i = new Invoice();
        i.setId(id);
        i.setUserId(USER_ID);
        i.setInvoiceId(invId);
        i.setClientName("Test Client");
        i.setInvoiceDate(LocalDate.now());
        i.setAmount(amount);
        i.setStatus("unpaid");
        i.setConfidenceScore(0);
        i.setMatchedTransactions(new ArrayList<>());
        return i;
    }

    private BankTransaction incomingTxn(String id, String txnId, double amount, String desc) {
        BankTransaction t = new BankTransaction();
        t.setId(id);
        t.setUserId(USER_ID);
        t.setTransactionId(txnId);
        t.setTransactionDate(LocalDate.now());
        t.setDescription(desc);
        t.setAmount(amount);
        t.setType("incoming");
        t.setStatus("unmatched");
        t.setConfidenceScore(0);
        return t;
    }

    private BankTransaction outgoingTxn(String id) {
        BankTransaction t = new BankTransaction();
        t.setId(id);
        t.setUserId(USER_ID);
        t.setTransactionId("TXN_OUT");
        t.setTransactionDate(LocalDate.now());
        t.setDescription("Office expense");
        t.setAmount(500);
        t.setType("outgoing");
        t.setStatus("unmatched");
        t.setConfidenceScore(0);
        return t;
    }

    /* =========================
       TESTS
    ========================= */

    @Test
    void testExactMatch_ShouldSaveTransactionAndInvoice() {
        Invoice invoice = invoice("inv1", "INV001", 1000);
        BankTransaction txn = incomingTxn("txn1", "TXN001", 1000, "Payment INV001");

        when(invoiceRepository.findByUserId(USER_ID)).thenReturn(List.of(invoice));
        when(bankTransactionRepository.findByUserId(USER_ID)).thenReturn(List.of(txn));
        when(reconciliationResultRepository.save(any())).thenReturn(new ReconciliationResult());

        ReconciliationResult result = reconciliationService.reconcile(USER_ID);

        assertNotNull(result);

        verify(bankTransactionRepository, atLeastOnce()).save(any(BankTransaction.class));
        verify(invoiceRepository, atLeastOnce()).save(any(Invoice.class));
    }

    @Test
    void testFuzzyMatch_CurrentBehavior_ShouldRemainUnmatched() {
        Invoice invoice = invoice("inv2", "INV002", 500);
        BankTransaction txn = incomingTxn(
                "txn2",
                "TXN002",
                500,
                "Payment from Beta Incorporated"
        );

        when(invoiceRepository.findByUserId(USER_ID)).thenReturn(List.of(invoice));
        when(bankTransactionRepository.findByUserId(USER_ID)).thenReturn(List.of(txn));
        when(reconciliationResultRepository.save(any())).thenReturn(new ReconciliationResult());

        ReconciliationResult result = reconciliationService.reconcile(USER_ID);

        assertNotNull(result);

        verify(bankTransactionRepository).save(argThat(t ->
                "unmatched".equals(t.getStatus())
        ));
    }

    @Test
    void testPartialPayment_ShouldSaveInvoice() {
        Invoice invoice = invoice("inv3", "INV003", 1000);
        BankTransaction t1 = incomingTxn("txn3", "TXN003", 600, "Partial");
        BankTransaction t2 = incomingTxn("txn4", "TXN004", 400, "Remaining");

        when(invoiceRepository.findByUserId(USER_ID)).thenReturn(List.of(invoice));
        when(bankTransactionRepository.findByUserId(USER_ID))
                .thenReturn(List.of(t1, t2));
        when(reconciliationResultRepository.save(any())).thenReturn(new ReconciliationResult());

        ReconciliationResult result = reconciliationService.reconcile(USER_ID);

        assertNotNull(result);
        verify(invoiceRepository, atLeastOnce()).save(any(Invoice.class));
    }

    @Test
    void testOverpayment_ShouldSaveInvoice() {
        Invoice invoice = invoice("inv4", "INV004", 1000);
        BankTransaction txn = incomingTxn("txn5", "TXN005", 1200, "Overpayment");

        when(invoiceRepository.findByUserId(USER_ID)).thenReturn(List.of(invoice));
        when(bankTransactionRepository.findByUserId(USER_ID)).thenReturn(List.of(txn));
        when(reconciliationResultRepository.save(any())).thenReturn(new ReconciliationResult());

        ReconciliationResult result = reconciliationService.reconcile(USER_ID);

        assertNotNull(result);
        verify(invoiceRepository, atLeastOnce()).save(any(Invoice.class));
    }

    @Test
    void testOutgoingTransactions_ShouldBeMarkedOutgoing() {
        BankTransaction txn = outgoingTxn("txn6");

        when(invoiceRepository.findByUserId(USER_ID)).thenReturn(Collections.emptyList());
        when(bankTransactionRepository.findByUserId(USER_ID)).thenReturn(List.of(txn));
        when(reconciliationResultRepository.save(any())).thenReturn(new ReconciliationResult());

        ReconciliationResult result = reconciliationService.reconcile(USER_ID);

        assertNotNull(result);

        verify(bankTransactionRepository).save(argThat(t ->
                "outgoing".equals(t.getStatus())
        ));
    }

    @Test
    void testManualLink_ShouldLinkAndAudit() {
        Invoice invoice = invoice("inv7", "INV007", 1000);
        BankTransaction txn = incomingTxn("txn7", "TXN007", 1000, "Manual");

        when(invoiceRepository.findById("inv7")).thenReturn(Optional.of(invoice));
        when(bankTransactionRepository.findById("txn7")).thenReturn(Optional.of(txn));

        reconciliationService.manualLink("inv7", "txn7", USER_ID, "Manual correction");

        verify(bankTransactionRepository).save(any(BankTransaction.class));
        verify(invoiceRepository).save(any(Invoice.class));
        verify(auditLogRepository).save(any(AuditLog.class));
    }
}
