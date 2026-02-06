package com.bankReconcilation.bank_reconciliation.repository;

import com.bankReconcilation.bank_reconciliation.model.AuditLog;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AuditLogRepository extends MongoRepository<AuditLog, String> {
    List<AuditLog> findByUserIdOrderByTimestampDesc(String userId);
    List<AuditLog> findByEntityIdOrderByTimestampDesc(String entityId);
}
