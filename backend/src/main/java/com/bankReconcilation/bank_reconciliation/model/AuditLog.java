package com.bankReconcilation.bank_reconciliation.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

@Document(collection = "audit_logs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    private String id;
    private String userId;
    private Date timestamp;
    private String action; // MANUAL_LINK, MANUAL_UNLINK, BULK_APPROVE, etc.
    private String entityType; // INVOICE, TRANSACTION
    private String entityId;
    private String beforeState;
    private String afterState;
    private String reason;
}
