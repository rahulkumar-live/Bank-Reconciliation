import React, { useState, useEffect } from 'react';
import { reconciliationAPI } from '../services/api';
import './Dashboard.css';

function Dashboard() {
  const [invoices, setInvoices] = useState([]);
  const [transactions, setTransactions] = useState([]);
  const [results, setResults] = useState(null);
  const [loading, setLoading] = useState(false);
  const [activeTab, setActiveTab] = useState('overview');
  const [filterStatus, setFilterStatus] = useState('');
  const [ledgerFile, setLedgerFile] = useState(null);
  const [statementFile, setStatementFile] = useState(null);
  const [uploadProgress, setUploadProgress] = useState('');
  const [selectedInvoice, setSelectedInvoice] = useState(null);
  const [selectedTransaction, setSelectedTransaction] = useState(null);
  const [linkReason, setLinkReason] = useState('');

  useEffect(() => {
    if (activeTab !== 'overview') {
      loadData();
    }
  }, [activeTab, filterStatus]);

  const loadData = async () => {
    try {
      if (activeTab === 'invoices') {
        const response = await reconciliationAPI.getInvoices(filterStatus || null);
        setInvoices(response.data);
      } else if (activeTab === 'transactions') {
        const response = await reconciliationAPI.getTransactions(filterStatus || null);
        setTransactions(response.data);
      } else if (activeTab === 'results') {
        const response = await reconciliationAPI.getResults();
        setResults(response.data);
      }
    } catch (error) {
      console.error('Error loading data:', error);
      alert('Failed to load data');
    }
  };

  const handleUploadLedger = async () => {
    if (!ledgerFile) {
      alert('Please select a ledger file');
      return;
    }
    setLoading(true);
    setUploadProgress('Uploading ledger...');
    try {
      const response = await reconciliationAPI.uploadLedger(ledgerFile);
      setUploadProgress(`Ledger uploaded: ${response.data.recordsProcessed} records processed, ${response.data.errors} errors`);
      if (response.data.warnings.length > 0) {
        console.log('Warnings:', response.data.warnings);
      }
      setLedgerFile(null);
      setTimeout(() => setUploadProgress(''), 5000);
    } catch (error) {
      setUploadProgress('Error uploading ledger');
      console.error(error);
    } finally {
      setLoading(false);
    }
  };

  const handleUploadStatement = async () => {
    if (!statementFile) {
      alert('Please select a statement file');
      return;
    }
    setLoading(true);
    setUploadProgress('Uploading bank statement...');
    try {
      const response = await reconciliationAPI.uploadStatement(statementFile);
      setUploadProgress(`Statement uploaded: ${response.data.recordsProcessed} records processed, ${response.data.errors} errors`);
      if (response.data.warnings.length > 0) {
        console.log('Warnings:', response.data.warnings);
      }
      setStatementFile(null);
      setTimeout(() => setUploadProgress(''), 5000);
    } catch (error) {
      setUploadProgress('Error uploading statement');
      console.error(error);
    } finally {
      setLoading(false);
    }
  };

  const handleReconcile = async () => {
    setLoading(true);
    setUploadProgress('Running reconciliation...');
    try {
      const response = await reconciliationAPI.reconcile();
      setResults(response.data);
      setUploadProgress(`Reconciliation complete! Processed in ${response.data.processingTimeMs}ms`);
      setTimeout(() => setUploadProgress(''), 5000);
      setActiveTab('results');
    } catch (error) {
      setUploadProgress('Error running reconciliation');
      console.error(error);
    } finally {
      setLoading(false);
    }
  };

  const handleManualLink = async () => {
    if (!selectedInvoice || !selectedTransaction) {
      alert('Please select both an invoice and a transaction');
      return;
    }
    try {
      await reconciliationAPI.manualLink(selectedInvoice.id, selectedTransaction.id, linkReason);
      alert('Transaction linked successfully');
      setSelectedInvoice(null);
      setSelectedTransaction(null);
      setLinkReason('');
      loadData();
    } catch (error) {
      console.error(error);
      alert('Failed to link transaction');
    }
  };

  const handleExport = async (exportType) => {
    try {
      let response;
      let filename;

      switch (exportType) {
        case 'reconciliation':
          response = await reconciliationAPI.exportReconciliation();
          filename = 'reconciliation_report.csv';
          break;
        case 'exceptions':
          response = await reconciliationAPI.exportExceptions();
          filename = 'exception_report.csv';
          break;
        case 'audit':
          response = await reconciliationAPI.exportAuditLog();
          filename = 'audit_log.csv';
          break;
        case 'summary':
          response = await reconciliationAPI.exportSummary();
          filename = 'summary_report.txt';
          break;
        default:
          return;
      }

      const url = window.URL.createObjectURL(new Blob([response.data]));
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', filename);
      document.body.appendChild(link);
      link.click();
      link.remove();
    } catch (error) {
      console.error('Export error:', error);
      alert('Failed to export data');
    }
  };

  const getStatusColor = (status) => {
    switch (status) {
      case 'paid':
      case 'matched':
        return '#28a745';
      case 'partially_paid':
      case 'partially_matched':
        return '#ffc107';
      case 'unpaid':
      case 'unmatched':
        return '#dc3545';
      case 'overpaid':
        return '#17a2b8';
      case 'outgoing':
        return '#6c757d';
      default:
        return '#6c757d';
    }
  };

  const handleClearData = async () => {
    if (window.confirm('Are you sure you want to clear all data? This cannot be undone.')) {
      try {
        await reconciliationAPI.clearData();
        alert('All data cleared successfully');
        setInvoices([]);
        setTransactions([]);
        setResults(null);
      } catch (error) {
        console.error(error);
        alert('Failed to clear data');
      }
    }
  };

  return (
    <div className="dashboard-container">
      <header className="dashboard-header">
        <h1>Bank Reconciliation Dashboard</h1>
        <button onClick={() => {
          localStorage.clear();
          window.location.href = '/login';
        }} className="btn-logout">
          Logout
        </button>
      </header>

      <nav className="dashboard-tabs">
        <button
          className={activeTab === 'overview' ? 'active' : ''}
          onClick={() => setActiveTab('overview')}
        >
          Upload & Reconcile
        </button>
        <button
          className={activeTab === 'results' ? 'active' : ''}
          onClick={() => setActiveTab('results')}
        >
          Results
        </button>
        <button
          className={activeTab === 'invoices' ? 'active' : ''}
          onClick={() => setActiveTab('invoices')}
        >
          Invoices
        </button>
        <button
          className={activeTab === 'transactions' ? 'active' : ''}
          onClick={() => setActiveTab('transactions')}
        >
          Transactions
        </button>
        <button
          className={activeTab === 'manual' ? 'active' : ''}
          onClick={() => setActiveTab('manual')}
        >
          Manual Link
        </button>
      </nav>

      <div className="dashboard-content">
        {activeTab === 'overview' && (
          <div className="upload-section">
            <h2>File Upload</h2>
            {uploadProgress && <div className="progress-message">{uploadProgress}</div>}

            <div className="upload-row">
              <div className="upload-box">
                <h3>Internal Ledger</h3>
                <input
                  type="file"
                  accept=".csv"
                  onChange={(e) => setLedgerFile(e.target.files[0])}
                />
                {ledgerFile && <p>Selected: {ledgerFile.name}</p>}
                <button onClick={handleUploadLedger} disabled={loading || !ledgerFile} className="btn-primary">
                  Upload Ledger
                </button>
              </div>

              <div className="upload-box">
                <h3>Bank Statement</h3>
                <input
                  type="file"
                  accept=".csv"
                  onChange={(e) => setStatementFile(e.target.files[0])}
                />
                {statementFile && <p>Selected: {statementFile.name}</p>}
                <button onClick={handleUploadStatement} disabled={loading || !statementFile} className="btn-primary">
                  Upload Statement
                </button>
              </div>
            </div>

            <div className="reconcile-section">
              <button onClick={handleReconcile} disabled={loading} className="btn-reconcile">
                {loading ? 'Processing...' : 'Run Reconciliation'}
              </button>
            </div>

            <div className="action-buttons">
              <h3>Export Options</h3>
              <button onClick={() => handleExport('reconciliation')} className="btn-export">
                Export Reconciliation Report
              </button>
              <button onClick={() => handleExport('exceptions')} className="btn-export">
                Export Exceptions
              </button>
              <button onClick={() => handleExport('audit')} className="btn-export">
                Export Audit Log
              </button>
              <button onClick={() => handleExport('summary')} className="btn-export">
                Export Summary
              </button>
              <button onClick={handleClearData} className="btn-danger">
                Clear All Data
              </button>
            </div>
          </div>
        )}

        {activeTab === 'results' && results && (
          <div className="results-section">
            <h2>Reconciliation Results</h2>
            <div className="metrics-grid">
              <div className="metric-card">
                <h3>Total Invoices</h3>
                <p className="metric-value">{results.totalInvoices}</p>
              </div>
              <div className="metric-card">
                <h3>Total Transactions</h3>
                <p className="metric-value">{results.totalTransactions}</p>
              </div>
              <div className="metric-card">
                <h3>Matched Invoices</h3>
                <p className="metric-value">{results.matchedInvoicesCount} ({results.matchedInvoicesPercent.toFixed(1)}%)</p>
              </div>
              <div className="metric-card">
                <h3>Matched Transactions</h3>
                <p className="metric-value">{results.matchedTransactionsCount} ({results.matchedTransactionsPercent.toFixed(1)}%)</p>
              </div>
              <div className="metric-card">
                <h3>Matched by Amount</h3>
                <p className="metric-value">{results.matchedAmountPercent.toFixed(1)}%</p>
              </div>
              <div className="metric-card">
                <h3>Outstanding Balance</h3>
                <p className="metric-value">${results.outstandingBalance.toFixed(2)}</p>
              </div>
              <div className="metric-card">
                <h3>Overpayment Credits</h3>
                <p className="metric-value">${results.overpaymentCredits.toFixed(2)}</p>
              </div>
              <div className="metric-card">
                <h3>Processing Time</h3>
                <p className="metric-value">{results.processingTimeMs}ms</p>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'invoices' && (
          <div className="table-section">
            <div className="filter-bar">
              <h2>Invoices</h2>
              <select value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
                <option value="">All Statuses</option>
                <option value="paid">Paid</option>
                <option value="partially_paid">Partially Paid</option>
                <option value="unpaid">Unpaid</option>
                <option value="overpaid">Overpaid</option>
              </select>
            </div>
            <table className="data-table">
              <thead>
                <tr>
                  <th>Invoice ID</th>
                  <th>Client Name</th>
                  <th>Amount</th>
                  <th>Date</th>
                  <th>Status</th>
                  <th>Confidence</th>
                  <th>Matched Txns</th>
                </tr>
              </thead>
              <tbody>
                {invoices.map((invoice) => (
                  <tr key={invoice.id}>
                    <td>{invoice.invoiceId}</td>
                    <td>{invoice.clientName}</td>
                    <td>${invoice.amount.toFixed(2)}</td>
                    <td>{invoice.date}</td>
                    <td>
                      <span className="status-badge" style={{ backgroundColor: getStatusColor(invoice.status) }}>
                        {invoice.status}
                      </span>
                    </td>
                    <td>{invoice.confidenceScore}%</td>
                    <td>{invoice.matchedTransactions.length}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {activeTab === 'transactions' && (
          <div className="table-section">
            <div className="filter-bar">
              <h2>Bank Transactions</h2>
              <select value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
                <option value="">All Statuses</option>
                <option value="matched">Matched</option>
                <option value="partially_matched">Partially Matched</option>
                <option value="unmatched">Unmatched</option>
                <option value="outgoing">Outgoing</option>
              </select>
            </div>
            <table className="data-table">
              <thead>
                <tr>
                  <th>Transaction ID</th>
                  <th>Date</th>
                  <th>Description</th>
                  <th>Amount</th>
                  <th>Type</th>
                  <th>Status</th>
                  <th>Matched Invoice</th>
                  <th>Confidence</th>
                </tr>
              </thead>
              <tbody>
                {transactions.map((txn) => (
                  <tr key={txn.id}>
                    <td>{txn.transactionId}</td>
                    <td>{txn.date}</td>
                    <td>{txn.description}</td>
                    <td>${txn.amount.toFixed(2)}</td>
                    <td>{txn.type}</td>
                    <td>
                      <span className="status-badge" style={{ backgroundColor: getStatusColor(txn.status) }}>
                        {txn.status}
                      </span>
                    </td>
                    <td>{txn.matchedInvoiceId || '-'}</td>
                    <td>{txn.confidenceScore}%</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {activeTab === 'manual' && (
          <div className="manual-link-section">
            <h2>Manual Link Transaction to Invoice</h2>
            <div className="manual-link-container">
              <div className="selection-box">
                <h3>Select Invoice</h3>
                <select onChange={(e) => {
                  const invoice = invoices.find(i => i.id === e.target.value);
                  setSelectedInvoice(invoice);
                }}>
                  <option value="">-- Select Invoice --</option>
                  {invoices.map((invoice) => (
                    <option key={invoice.id} value={invoice.id}>
                      {invoice.invoiceId} - {invoice.clientName} - ${invoice.amount}
                    </option>
                  ))}
                </select>
              </div>

              <div className="selection-box">
                <h3>Select Transaction</h3>
                <select onChange={(e) => {
                  const txn = transactions.find(t => t.id === e.target.value);
                  setSelectedTransaction(txn);
                }}>
                  <option value="">-- Select Transaction --</option>
                  {transactions.filter(t => t.type === 'incoming').map((txn) => (
                    <option key={txn.id} value={txn.id}>
                      {txn.transactionId} - {txn.description} - ${txn.amount}
                    </option>
                  ))}
                </select>
              </div>

              <div className="selection-box">
                <h3>Reason (Optional)</h3>
                <textarea
                  value={linkReason}
                  onChange={(e) => setLinkReason(e.target.value)}
                  placeholder="Enter reason for manual link..."
                  rows="3"
                />
              </div>

              <button onClick={handleManualLink} className="btn-primary">
                Link Transaction
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

export default Dashboard;
