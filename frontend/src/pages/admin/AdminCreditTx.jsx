import { useState, useEffect } from 'react';
import { getAdminCreditTx, getAdminCompanies } from '../../api/adminApi';

const TYPE_COLORS = {
  ISSUANCE: 'bg-emerald-100 text-emerald-800 border-emerald-200',
  RETIREMENT: 'bg-purple-100 text-purple-800 border-purple-200',
  TRANSFER: 'bg-blue-100 text-blue-800 border-blue-200',
};

export default function AdminCreditTx() {
  const [transactions, setTransactions] = useState([]);
  const [companies, setCompanies] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [companyFilter, setCompanyFilter] = useState('');
  const [typeFilter, setTypeFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    fetchTransactions();
    fetchCompanies();
  }, [page, companyFilter, typeFilter]);

  const fetchCompanies = async () => {
    try {
      const data = await getAdminCompanies(0, 100);
      setCompanies(data.content || []);
    } catch (err) {
      console.error('Failed to load companies', err);
    }
  };

  const fetchTransactions = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminCreditTx(page, 10, companyFilter, typeFilter);
      setTransactions(data.content || []);
      setTotalPages(data.totalPages || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to fetch credit transactions');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Credit Ledger Transactions</h1>
          <p className="text-sm text-gray-500 mt-1">
            Global immutable ledger of all Carbon Credit Token (CCT) issuances, retirements, and transfers.
          </p>
        </div>
        <button
          onClick={fetchTransactions}
          className="px-4 py-2 bg-white border border-gray-300 rounded-lg text-sm font-medium text-gray-700 hover:bg-gray-50 shadow-sm"
        >
          🔄 Refresh
        </button>
      </div>

      {/* Filters */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm flex flex-col sm:flex-row gap-4 items-center justify-between">
        <div className="flex flex-1 w-full sm:w-auto gap-4">
          <select
            value={companyFilter}
            onChange={(e) => { setCompanyFilter(e.target.value); setPage(0); }}
            className="px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
          >
            <option value="">All Companies</option>
            {companies.map((c) => (
              <option key={c.id} value={c.id}>{c.name}</option>
            ))}
          </select>

          <select
            value={typeFilter}
            onChange={(e) => { setTypeFilter(e.target.value); setPage(0); }}
            className="px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
          >
            <option value="">All Transaction Types</option>
            <option value="ISSUANCE">ISSUANCE</option>
            <option value="RETIREMENT">RETIREMENT</option>
            <option value="TRANSFER">TRANSFER</option>
          </select>
        </div>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-lg text-sm">
          {error}
        </div>
      )}

      {/* Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <table className="min-w-full divide-y divide-gray-200 text-left text-sm">
          <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-xs tracking-wider">
            <tr>
              <th className="px-6 py-3.5">Tx ID</th>
              <th className="px-6 py-3.5">Company</th>
              <th className="px-6 py-3.5">Type</th>
              <th className="px-6 py-3.5">Amount (CCT)</th>
              <th className="px-6 py-3.5">Counterparty</th>
              <th className="px-6 py-3.5">Status</th>
              <th className="px-6 py-3.5">Timestamp</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  Loading credit transactions...
                </td>
              </tr>
            ) : transactions.length === 0 ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  No credit transactions found.
                </td>
              </tr>
            ) : (
              transactions.map((tx) => (
                <tr key={tx.id} className="hover:bg-gray-50 transition-colors">
                  <td className="px-6 py-4 font-mono text-xs text-gray-600">#{tx.id}</td>
                  <td className="px-6 py-4 font-semibold text-gray-900">{tx.companyName}</td>
                  <td className="px-6 py-4">
                    <span className={`px-2.5 py-1 rounded-full text-xs font-semibold border ${TYPE_COLORS[tx.transactionType] || 'bg-gray-100'}`}>
                      {tx.transactionType}
                    </span>
                  </td>
                  <td className="px-6 py-4 font-mono font-bold text-gray-900">
                    {tx.amount} CCT
                  </td>
                  <td className="px-6 py-4 text-gray-600 text-xs">
                    {tx.counterpartyCompanyName || '—'}
                  </td>
                  <td className="px-6 py-4">
                    <span className="px-2 py-0.5 rounded text-xs font-semibold bg-gray-100 text-gray-800">
                      {tx.status}
                    </span>
                  </td>
                  <td className="px-6 py-4 text-xs text-gray-500">
                    {tx.timestamp ? new Date(tx.timestamp).toLocaleString() : '—'}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>

        {/* Pagination Bar */}
        <div className="px-6 py-4 border-t border-gray-200 flex justify-between items-center text-xs text-gray-500">
          <span>Page {page + 1} of {Math.max(totalPages, 1)}</span>
          <div className="space-x-2">
            <button
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              disabled={page === 0}
              className="px-3 py-1.5 border border-gray-300 rounded hover:bg-gray-50 disabled:opacity-50"
            >
              Previous
            </button>
            <button
              onClick={() => setPage((p) => p + 1)}
              disabled={page + 1 >= totalPages}
              className="px-3 py-1.5 border border-gray-300 rounded hover:bg-gray-50 disabled:opacity-50"
            >
              Next
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
