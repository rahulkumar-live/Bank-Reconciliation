# API Documentation - Bank Reconciliation System

Base URL: `http://localhost:8080/api`

## Authentication

All endpoints except `/auth/*` require JWT token in header:
```
Authorization: Bearer <token>
```

---

## Auth Endpoints

### POST /auth/register
Register a new user

**Request:**
```json
{
  "email": "user@example.com",
  "password": "password123",
  "role": "editor"  // admin, editor, or viewer
}
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIs...",
  "userId": "507f1f77bcf86cd799439011",
  "email": "user@example.com",
  "role": "editor"
}
```

### POST /auth/login
Login existing user

**Request:**
```json
{
  "email": "user@example.com",
  "password": "password123"
}
```

**Response:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiIs...",
  "userId": "507f1f77bcf86cd799439011",
  "email": "user@example.com",
  "role": "editor"
}
```

### GET /auth/me
Get current user info

**Response:**
```json
{
  "userId": "507f1f77bcf86cd799439011",
  "email": "user@example.com",
  "role": "editor"
}
```

---

## Reconciliation Endpoints

### POST /reconciliation/upload/ledger
Upload internal ledger CSV

**Request:**
- Content-Type: `multipart/form-data`
- Body: `file` (CSV file)

**Response:**
```json
{
  "success": true,
  "recordsProcessed": 40,
  "errors": 0,
  "warnings": []
}
```

### POST /reconciliation/upload/statement
Upload bank statement CSV

**Request:**
- Content-Type: `multipart/form-data`
- Body: `file` (CSV file)

**Response:**
```json
{
  "success": true,
  "recordsProcessed": 65,
  "errors": 0,
  "warnings": ["Line 23: Date format ambiguous, using default"]
}
```

### POST /reconciliation/reconcile
Run reconciliation process

**Response:**
```json
{
  "id": "507f1f77bcf86cd799439011",
  "userId": "user123",
  "timestamp": "2024-02-03T10:30:00Z",
  "processingTimeMs": 85,
  "totalInvoices": 40,
  "totalTransactions": 65,
  "matchedInvoicesCount": 35,
  "matchedTransactionsCount": 42,
  "matchedInvoicesPercent": 87.5,
  "matchedTransactionsPercent": 64.6,
  "matchedAmountPercent": 92.3,
  "outstandingBalance": 5000.00,
  "overpaymentCredits": 250.00
}
```

### GET /reconciliation/invoices?status={status}
Get all invoices

**Query Parameters:**
- `status` (optional): Filter by status (paid, partially_paid, unpaid, overpaid)

**Response:**
```json
[
  {
    "id": "507f1f77bcf86cd799439011",
    "userId": "user123",
    "invoiceId": "INV001",
    "clientName": "Acme Corp",
    "amount": 1000.00,
    "date": "2024-01-15",
    "status": "paid",
    "confidenceScore": 100,
    "matchedTransactions": ["txn1", "txn2"],
    "notes": null
  }
]
```

### GET /reconciliation/transactions?status={status}&type={type}
Get all bank transactions

**Query Parameters:**
- `status` (optional): matched, partially_matched, unmatched, outgoing
- `type` (optional): incoming, outgoing

**Response:**
```json
[
  {
    "id": "507f1f77bcf86cd799439011",
    "userId": "user123",
    "transactionId": "TXN001",
    "date": "2024-01-15",
    "description": "Payment from Acme Corp",
    "amount": 1000.00,
    "type": "incoming",
    "reference": "INV001",
    "status": "matched",
    "matchedInvoiceId": "INV001",
    "confidenceScore": 100
  }
]
```

### GET /reconciliation/results
Get latest reconciliation results

**Response:**
```json
{
  "id": "507f1f77bcf86cd799439011",
  "processingTimeMs": 85,
  "totalInvoices": 40,
  "matchedInvoicesPercent": 87.5,
  ...
}
```

### POST /reconciliation/manual-link
Manually link transaction to invoice

**Request:**
```json
{
  "invoiceId": "507f1f77bcf86cd799439011",
  "transactionId": "507f1f77bcf86cd799439012",
  "reason": "Correcting system mismatch"
}
```

**Response:**
```json
{
  "success": true,
  "message": "Transaction linked successfully"
}
```

### POST /reconciliation/manual-unlink
Manually unlink transaction from invoice

**Request:**
```json
{
  "invoiceId": "507f1f77bcf86cd799439011",
  "transactionId": "507f1f77bcf86cd799439012",
  "reason": "Incorrect match"
}
```

**Response:**
```json
{
  "success": true,
  "message": "Transaction unlinked successfully"
}
```

### GET /reconciliation/audit-logs
Get audit log of all manual changes

**Response:**
```json
[
  {
    "id": "507f1f77bcf86cd799439011",
    "userId": "user123",
    "timestamp": "2024-02-03T10:30:00Z",
    "action": "MANUAL_LINK",
    "entityType": "INVOICE",
    "entityId": "invoice1",
    "beforeState": "Invoice: unpaid, Transaction: unmatched",
    "afterState": "Invoice: paid, Transaction: matched",
    "reason": "Correcting system mismatch"
  }
]
```

---

## Export Endpoints

### GET /reconciliation/export/reconciliation
Export reconciliation report as CSV

**Response:**
- Content-Type: `text/csv`
- File: `reconciliation_report.csv`

### GET /reconciliation/export/exceptions
Export unmatched items as CSV

**Response:**
- Content-Type: `text/csv`
- File: `exception_report.csv`

### GET /reconciliation/export/audit-log
Export audit log as CSV

**Response:**
- Content-Type: `text/csv`
- File: `audit_log.csv`

### GET /reconciliation/export/summary
Export summary report as text

**Response:**
- Content-Type: `text/plain`
- File: `summary_report.txt`

### DELETE /reconciliation/clear-data
Clear all user data (invoices, transactions)

**Response:**
```json
{
  "success": true,
  "message": "All data cleared"
}
```

---

## Error Responses

All endpoints may return these error responses:

### 400 Bad Request
```json
{
  "error": "Invalid file format"
}
```

### 401 Unauthorized
```json
{
  "error": "Invalid or expired token"
}
```

### 404 Not Found
```json
{
  "error": "Invoice not found"
}
```

### 500 Internal Server Error
```json
{
  "error": "Unexpected error occurred"
}
```

---

## Rate Limits

Current implementation has no rate limits. Production would enforce:
- 100 requests/minute per user
- 10 file uploads/hour per user
- 5 reconciliations/hour per user

---

## Testing with cURL

```bash
# Register
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123","role":"editor"}'

# Login
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@example.com","password":"password123"}'

# Upload (with token from login)
curl -X POST http://localhost:8080/api/reconciliation/upload/ledger \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -F "file=@internal_ledger.csv"

# Reconcile
curl -X POST http://localhost:8080/api/reconciliation/reconcile \
  -H "Authorization: Bearer YOUR_TOKEN"

# Get Results
curl -X GET http://localhost:8080/api/reconciliation/results \
  -H "Authorization: Bearer YOUR_TOKEN"
```

---

## Postman Collection

Import this into Postman for easy testing:

```json
{
  "info": {
    "name": "Bank Reconciliation API",
    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
  },
  "item": [
    {
      "name": "Auth",
      "item": [
        {
          "name": "Register",
          "request": {
            "method": "POST",
            "url": "{{base_url}}/auth/register",
            "body": {
              "mode": "raw",
              "raw": "{\"email\":\"test@example.com\",\"password\":\"password123\",\"role\":\"editor\"}"
            }
          }
        }
      ]
    }
  ],
  "variable": [
    {
      "key": "base_url",
      "value": "http://localhost:8080/api"
    }
  ]
}
```
