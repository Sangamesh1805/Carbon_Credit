import React, { useState, useEffect } from 'react';
import { getCreditTransactions } from '../api/creditApi';
import StatusBadge from '../components/StatusBadge';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import Pagination from '../components/Pagination';

export default function Transactions() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [transactions, setTransactions] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const pageSize = 15;

  const [typeFilter, setTypeFilter] = useState('ALL');

  const fetchTransactions = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getCreditTransactions(page, pageSize);
      let content = data.content || [];
      if (typeFilter !== 'ALL') {
        content = content.filter((tx) => tx.transactionType === typeFilter);
      }
      setTransactions(content);
      setTotalPages(data.totalPages || 1);
      setTotalElements(data.totalElements || content.length);
    } catch (err) {
      console.error('Failed to fetch transactions:', err);
      setError('Unable to load credit transaction records. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchTransactions();
  }, [page, typeFilter]);

  const formatHash = (hash) => {
    if (!hash) return '—';
    return `${hash.slice(0, 8)}...${hash.slice(-6)}`;
  };

  const getAmountDisplay = (tx) => {
    const isCredit = tx.transactionType === 'ISSUANCE' || tx.transactionType === 'PURCHASE';
    const isDebit = tx.transactionType === 'SALE' || tx.transactionType === 'TRANSFER' || tx.transactionType === 'RETIREMENT';

    return (
      <span
        className={`font-mono font-bold ${
          isCredit ? 'text-emerald-700' : isDebit ? 'text-red-700' : 'text-gray-900'
        }`}
      >
        {isCredit ? `+${tx.amount}` : `-${tx.amount}`} CCT
      </span>
    );
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">Credit Ledger & Transactions</h1>
          <p className="mt-1 text-sm text-gray-500">
            Audit log of all token issuances, peer-to-peer transfers, marketplace trades, and compliance retirements.
          </p>
        </div>

        <button
          onClick={fetchTransactions}
          disabled={loading}
          className="self-start md:self-auto px-4 py-2 bg-white border border-gray-200 text-gray-700 hover:bg-gray-50 text-xs font-semibold rounded-xl shadow-xs transition-colors cursor-pointer flex items-center space-x-1.5 disabled:opacity-50"
        >
          <span>🔄</span>
          <span>Refresh Ledger</span>
        </button>
      </div>

      {/* Filter toolbar */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-xs flex flex-col sm:flex-row items-center justify-between gap-4">
        <div className="flex items-center space-x-3 w-full sm:w-auto">
          <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">
            Transaction Type:
          </label>
          <select
            value={typeFilter}
            onChange={(e) => {
              setTypeFilter(e.target.value);
              setPage(0);
            }}
            className="text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-1.5 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
          >
            <option value="ALL">All Types</option>
            <option value="ISSUANCE">ISSUANCE (Minted from Surplus)</option>
            <option value="PURCHASE">PURCHASE (Marketplace Buy)</option>
            <option value="SALE">SALE (Marketplace Sell)</option>
            <option value="TRANSFER">TRANSFER (Peer Transfer)</option>
            <option value="RETIREMENT">RETIREMENT (Deficit Offset)</option>
          </select>
        </div>

        {typeFilter !== 'ALL' && (
          <button
            onClick={() => setTypeFilter('ALL')}
            className="text-xs text-emerald-600 hover:text-emerald-700 font-semibold cursor-pointer"
          >
            Clear Filter
          </button>
        )}
      </div>

      {/* Transactions Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-gray-100 flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-gray-900">Credit Audit Ledger</h3>
            <p className="text-xs text-gray-500">Immutable credit balances tracked 1:1 with on-chain events</p>
          </div>
        </div>

        {error ? (
          <div className="p-8 text-center text-xs text-red-600">
            <span>{error}</span>
          </div>
        ) : loading ? (
          <div className="p-6">
            <LoadingSkeleton type="table" rows={6} cols={7} />
          </div>
        ) : transactions.length === 0 ? (
          <EmptyState
            icon="📜"
            title="No Credit Transactions Found"
            description="You have no recorded credit transactions under the selected filter criteria."
            className="border-0 shadow-none"
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-gray-50">
                <tr>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Timestamp</th>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Type</th>
                  <th className="px-6 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Amount</th>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Counterparty</th>
                  <th className="px-6 py-3.5 text-center font-bold text-gray-600 uppercase tracking-wider">Status</th>
                  <th className="px-6 py-3.5 text-center font-bold text-gray-600 uppercase tracking-wider">Settlement Ref</th>
                  <th className="px-6 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Blockchain Hash</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100 bg-white">
                {transactions.map((tx) => (
                  <tr key={tx.id} className="hover:bg-gray-50/80 transition-colors">
                    <td className="px-6 py-3.5 whitespace-nowrap text-gray-600 font-mono">
                      {tx.timestamp ? new Date(tx.timestamp).toLocaleString() : '—'}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap">
                      <span className="font-semibold text-gray-900 bg-gray-100 px-2 py-0.5 rounded text-[11px]">
                        {tx.transactionType}
                      </span>
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-right">
                      {getAmountDisplay(tx)}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-gray-700">
                      {tx.counterpartyCompanyName ? (
                        <div>
                          <span className="font-semibold block">{tx.counterpartyCompanyName}</span>
                          {tx.counterpartyWalletAddress && (
                            <span className="text-[10px] text-gray-400 font-mono">
                              {formatHash(tx.counterpartyWalletAddress)}
                            </span>
                          )}
                        </div>
                      ) : (
                        <span className="text-gray-400">—</span>
                      )}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-center">
                      <StatusBadge status={tx.status} size="xs" />
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-center font-mono text-gray-500">
                      {tx.settlementId ? `#${tx.settlementId}` : '—'}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-right">
                      {tx.txHash ? (
                        <a
                          href={`https://sepolia.etherscan.io/tx/${tx.txHash}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="font-mono text-emerald-600 hover:text-emerald-700 hover:underline inline-flex items-center space-x-1"
                        >
                          <span>{formatHash(tx.txHash)}</span>
                          <span className="text-[10px]">↗</span>
                        </a>
                      ) : (
                        <span className="text-gray-400 font-mono">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <Pagination
          currentPage={page}
          totalPages={totalPages}
          totalElements={totalElements}
          pageSize={pageSize}
          onPageChange={(newPage) => setPage(newPage)}
        />
      </div>
    </div>
  );
}
