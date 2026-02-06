package com.bankReconcilation.bank_reconciliation.repository;

import com.bankReconcilation.bank_reconciliation.model.Invoice;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends MongoRepository<Invoice, String> {

    List<Invoice> findByUserId(String userId);
    List<Invoice> findByUserIdAndStatus(String userId, String status);
    Optional<Invoice> findByInvoiceId(String invoiceId);
}