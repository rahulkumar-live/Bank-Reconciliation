# Quick Start Guide - Bank Reconciliation System

Get up and running in 5 minutes!


## Manual Setup

### Prerequisites
- Java 17+
- Node.js 20+
- MongoDB 5.0+ (running)

### Step 1: Start MongoDB
```bash
# macOS
brew services start mongodb-community

# Linux
sudo systemctl start mongod

# Windows
net start MongoDB
```

### Step 2: Start Backend
```bash
cd backend
mvn clean install
mvn spring-boot:run
```
✅ Backend running on http://localhost:8080

### Step 3: Start Frontend
```bash
cd frontend
npm install
npm start
```
✅ Frontend running on http://localhost:3000

---

## First Time Usage

1. **Register**: Go to http://localhost:3000/register
   - Email: test@example.com
   - Password: password123
   - Role: Editor

2. **Upload Files**: 
   - Upload Internal Ledger CSV
   - Upload Bank Statement CSV

3. **Run Reconciliation**: Click "Run Reconciliation"

4. **View Results**: Check the Results tab for metrics

5. **Explore**: 
   - View invoices and transactions in their tabs
   - Try manual linking in the Manual Link tab
   - Export reports

---

## Troubleshooting

### "Port 8080 already in use"
```bash
# Find and kill process on port 8080
lsof -ti:8080 | xargs kill -9

# Or change port in backend/src/main/resources/application.yaml
server:
   port=8081
```

### "Cannot find module 'react'"
```bash
cd frontend
rm -rf node_modules package-lock.json
npm install
```

---

## Sample Data

Create your own CSV files with same format as in CSV Folder Files:

**internal_ledger.csv:**
```csv
invoice_id	client_name	invoice_date	due_date	amount	status
INV-001	Quantum Logistics Ltd	2025-12-01	2025-12-15	2450	paid
```

**bank_statement.csv:**
```csv
transaction_id	transaction_date	description	amount	reference	type
TXN-001	2025-12-01	QUANTUM LOGISTICS LTD	2450	INV-001	incoming
```

---

## Testing

```bash
cd backend
mvn test
```

Expected output:
```
Tests run: 5, Failures: 1, Errors: 0, Skipped: 0
```

---

## Need Help?

Check the full README.md for:
- Detailed architecture explanation
- Scaling strategy discussion
- Complete API documentation
- Production deployment guide

**Common Issues**: See README.md → Troubleshooting section
