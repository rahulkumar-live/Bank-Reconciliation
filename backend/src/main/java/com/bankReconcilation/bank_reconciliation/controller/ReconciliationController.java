package com.bankReconcilation.bank_reconciliation.controller;


import com.bankReconcilation.bank_reconciliation.model.AuditLog;
import com.bankReconcilation.bank_reconciliation.model.BankTransaction;
import com.bankReconcilation.bank_reconciliation.model.Invoice;
import com.bankReconcilation.bank_reconciliation.model.ReconciliationResult;
import com.bankReconcilation.bank_reconciliation.repository.AuditLogRepository;
import com.bankReconcilation.bank_reconciliation.repository.BankTransactionRepository;
import com.bankReconcilation.bank_reconciliation.repository.InvoiceRepository;
import com.bankReconcilation.bank_reconciliation.repository.ReconciliationResultRepository;
import com.bankReconcilation.bank_reconciliation.security.JwtUtil;
import com.bankReconcilation.bank_reconciliation.service.ExportService;
import com.bankReconcilation.bank_reconciliation.service.FileUploadService;
import com.bankReconcilation.bank_reconciliation.service.ReconciliationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private FileUploadService fileUploadService;

    @Autowired
    private ExportService exportService;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private BankTransactionRepository bankTransactionRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ReconciliationResultRepository reconciliationResultRepository;

    @Autowired
    private JwtUtil jwtUtil;

    @PostMapping("/upload/ledger")
    public ResponseEntity<?> uploadLedger(@RequestParam("file") MultipartFile file,
                                          @RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            FileUploadService.UploadResult result = fileUploadService.uploadInternalLedger(file, userId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("recordsProcessed", result.getSuccessCount());
            response.put("errors", result.getErrorCount());
            response.put("warnings", result.getWarnings());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/upload/statement")
    public ResponseEntity<?> uploadStatement(@RequestParam("file") MultipartFile file,
                                             @RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            FileUploadService.UploadResult result = fileUploadService.uploadBankStatement(file, userId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("recordsProcessed", result.getSuccessCount());
            response.put("errors", result.getErrorCount());
            response.put("warnings", result.getWarnings());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/reconcile")
    public ResponseEntity<?> reconcile(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            ReconciliationResult result = reconciliationService.reconcile(userId);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/invoices")
    public ResponseEntity<?> getInvoices(@RequestHeader("Authorization") String authHeader,
                                         @RequestParam(required = false) String status) {
        try {
            String userId = extractUserId(authHeader);
            List<Invoice> invoices;

            if (status != null && !status.isEmpty()) {
                invoices = invoiceRepository.findByUserIdAndStatus(userId, status);
            } else {
                invoices = invoiceRepository.findByUserId(userId);
            }

            return ResponseEntity.ok(invoices);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/transactions")
    public ResponseEntity<?> getTransactions(@RequestHeader("Authorization") String authHeader,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String type) {
        try {
            String userId = extractUserId(authHeader);
            List<BankTransaction> transactions;

            if (status != null && !status.isEmpty()) {
                transactions = bankTransactionRepository.findByUserIdAndStatus(userId, status);
            } else if (type != null && !type.isEmpty()) {
                transactions = bankTransactionRepository.findByUserIdAndType(userId, type);
            } else {
                transactions = bankTransactionRepository.findByUserId(userId);
            }

            return ResponseEntity.ok(transactions);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/results")
    public ResponseEntity<?> getResults(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            List<ReconciliationResult> results = reconciliationResultRepository.findByUserIdOrderByTimestampDesc(userId);

            if (results.isEmpty()) {
                return ResponseEntity.ok(Map.of("message", "No reconciliation results found"));
            }

            return ResponseEntity.ok(results.get(0));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/manual-link")
    public ResponseEntity<?> manualLink(@RequestBody Map<String, String> request,
                                        @RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            String invoiceId = request.get("invoiceId");
            String transactionId = request.get("transactionId");
            String reason = request.get("reason");

            reconciliationService.manualLink(invoiceId, transactionId, userId, reason);

            return ResponseEntity.ok(Map.of("success", true, "message", "Transaction linked successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/manual-unlink")
    public ResponseEntity<?> manualUnlink(@RequestBody Map<String, String> request,
                                          @RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            String invoiceId = request.get("invoiceId");
            String transactionId = request.get("transactionId");
            String reason = request.get("reason");

            reconciliationService.manualUnlink(invoiceId, transactionId, userId, reason);

            return ResponseEntity.ok(Map.of("success", true, "message", "Transaction unlinked successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<?> getAuditLogs(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            List<AuditLog> logs = auditLogRepository.findByUserIdOrderByTimestampDesc(userId);
            return ResponseEntity.ok(logs);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/export/reconciliation")
    public ResponseEntity<?> exportReconciliation(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            byte[] data = exportService.exportReconciliationReport(userId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv"));
            headers.setContentDispositionFormData("attachment", "reconciliation_report.csv");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/export/exceptions")
    public ResponseEntity<?> exportExceptions(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            byte[] data = exportService.exportExceptionReport(userId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv"));
            headers.setContentDispositionFormData("attachment", "exception_report.csv");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/export/audit-log")
    public ResponseEntity<?> exportAuditLog(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            byte[] data = exportService.exportAuditLog(userId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv"));
            headers.setContentDispositionFormData("attachment", "audit_log.csv");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/export/summary")
    public ResponseEntity<?> exportSummary(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            byte[] data = exportService.exportSummaryReport(userId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN);
            headers.setContentDispositionFormData("attachment", "summary_report.txt");

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(data);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/clear-data")
    public ResponseEntity<?> clearData(@RequestHeader("Authorization") String authHeader) {
        try {
            String userId = extractUserId(authHeader);
            invoiceRepository.deleteAll(invoiceRepository.findByUserId(userId));
            bankTransactionRepository.deleteAll(bankTransactionRepository.findByUserId(userId));

            return ResponseEntity.ok(Map.of("success", true, "message", "All data cleared"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private String extractUserId(String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        return jwtUtil.extractUserId(token);
    }

}
