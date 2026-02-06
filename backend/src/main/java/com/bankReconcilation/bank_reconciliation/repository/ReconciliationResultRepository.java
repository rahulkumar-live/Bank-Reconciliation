package com.bankReconcilation.bank_reconciliation.repository;

import com.bankReconcilation.bank_reconciliation.model.ReconciliationResult;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReconciliationResultRepository extends MongoRepository<ReconciliationResult, String> {
    List<ReconciliationResult> findByUserIdOrderByTimestampDesc(String userId);
}
