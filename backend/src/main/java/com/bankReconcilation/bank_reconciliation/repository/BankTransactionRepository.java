package com.bankReconcilation.bank_reconciliation.repository;

import com.bankReconcilation.bank_reconciliation.model.BankTransaction;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BankTransactionRepository extends MongoRepository<BankTransaction, String> {

    List<BankTransaction> findByUserId(String userId);
    List<BankTransaction> findByUserIdAndType(String userId, String type);
    Optional<BankTransaction> findByTransactionId(String transactionId);
    List<BankTransaction> findByUserIdAndStatus(String userId, String status);
}
