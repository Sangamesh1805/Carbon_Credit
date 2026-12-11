import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getCompanySettlements, getCompanySettlement } from '../api/companyApi';
import StatusBadge from '../components/StatusBadge';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import Pagination from '../components/Pagination';

export default function Settlements() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Settlements list
  const [settlements, setSettlements] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const pageSize = 10;

  // Filter
  const [statusFilter, setStatusFilter] = useState('ALL');

  // Detail Modal
  const [selectedSettlement, setSelectedSettlement] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);

  const fetchSettlements = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getCompanySettlements(page, pageSize);
      let content = data.content || [];
      if (statusFilter !== 'ALL') {
        content = content.filter((s) => s.status === statusFilter);
      }
      setSettlements(content);
      setTotalPages(data.totalPages || 1);
      setTotalElements(data.totalElements || content.length);
    } catch (err) {
      console.error('Failed to fetch settlements:', err);
      setError('Unable to load settlement records. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchSettlements();
  }, [page, statusFilter]);

  const handleOpenDetail = async (item) => {
    setDetailLoading(true);
    try {
      const detail = await getCompanySettlement(item.id);
      setSelectedSettlement(detail);
    } catch (err) {
      console.warn('Fallback to row item for settlement detail:', err);
      setSelectedSettlement(item);
    } finally {
      setDetailLoading(false);
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">Settlement Records</h1>
          <p className="mt-1 text-sm text-gray-500">
            Monthly compliance auditing, surplus token minting ledger, and deficit offset accounting.
          </p>
        </div>

        <button
          onClick={fetchSettlements}
          disabled={loading}
          className="self-start md:self-auto px-4 py-2 bg-white border border-gray-200 text-gray-700 hover:bg-gray-50 text-xs font-semibold rounded-xl shadow-xs transition-colors cursor-pointer flex items-center space-x-1.5 disabled:opacity-50"
        >
          <span>🔄</span>
          <span>Refresh Settlements</span>
        </button>
      </div>

      {/* Rules Explainer Banner */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-4 bg-emerald-50/70 border border-emerald-200 rounded-2xl text-xs space-y-1 text-emerald-900">
          <span className="font-bold uppercase tracking-wide text-[11px] text-emerald-800 flex items-center space-x-1">
            <span>🌿</span>
            <span>Surplus Issuance Rule: floor(surplus)</span>
          </span>
          <p className="text-emerald-700 leading-relaxed">
            When verified emissions are below your monthly threshold, whole-number Carbon Credit Tokens (1 CCT = 1 t CO₂)
            are minted directly to your verified Web3 wallet. Partial tonnes are rounded down.
          </p>
        </div>

        <div className="p-4 bg-red-50/70 border border-red-200 rounded-2xl text-xs space-y-1 text-red-900">
          <span className="font-bold uppercase tracking-wide text-[11px] text-red-800 flex items-center space-x-1">
            <span>⚖️</span>
            <span>Deficit Resolution Rule: ceil(deficit)</span>
          </span>
          <p className="text-red-700 leading-relaxed">
            When emissions exceed your limit, you must acquire and permanently retire whole CCT credits (rounded up).
            Retirement transactions are validated on-chain to restore compliance standing.
          </p>
        </div>
      </div>

      {/* Filter toolbar */}
      <div className="bg-white rounded-2xl border border-gray-200 p-4 shadow-xs flex flex-col sm:flex-row items-center justify-between gap-4">
        <div className="flex items-center space-x-3 w-full sm:w-auto">
          <label className="text-xs font-semibold text-gray-500 uppercase tracking-wider">
            Status Filter:
          </label>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
            className="text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-1.5 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
          >
            <option value="ALL">All Settlement Statuses</option>
            <option value="SURPLUS">SURPLUS (Credits Minted/Pending)</option>
            <option value="CREDIT_REQUIRED">CREDIT_REQUIRED (Deficit Unresolved)</option>
            <option value="ISSUED">ISSUED (Confirmed on Blockchain)</option>
            <option value="RESOLVED">RESOLVED (Deficit Fully Retired)</option>
            <option value="PARTIALLY_RESOLVED">PARTIALLY RESOLVED</option>
            <option value="PENDING">PENDING</option>
          </select>
        </div>

        {statusFilter !== 'ALL' && (
          <button
            onClick={() => setStatusFilter('ALL')}
            className="text-xs text-emerald-600 hover:text-emerald-700 font-semibold cursor-pointer"
          >
            Clear Filter
          </button>
        )}
      </div>

      {/* Settlements Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-gray-100 flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-gray-900">Historical Monthly Settlements</h3>
            <p className="text-xs text-gray-500">Immutable monthly calculation snapshots certified by the platform</p>
          </div>
        </div>

        {error ? (
          <div className="p-8 text-center text-xs text-red-600">
            <span>{error}</span>
          </div>
        ) : loading ? (
          <div className="p-6">
            <LoadingSkeleton type="table" rows={6} cols={8} />
          </div>
        ) : settlements.length === 0 ? (
          <EmptyState
            icon="⚖️"
            title="No Settlement Records Found"
            description="No monthly settlements have been executed yet, or none match the selected filter."
            className="border-0 shadow-none"
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-gray-50">
                <tr>
                  <th className="px-5 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Period</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Limit</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Verified Emissions</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Surplus / Deficit</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Credits Issued</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Credits Required</th>
                  <th className="px-5 py-3.5 text-center font-bold text-gray-600 uppercase tracking-wider">Status</th>
                  <th className="px-5 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100 bg-white">
                {settlements.map((s) => (
                  <tr key={s.id} className="hover:bg-gray-50/80 transition-colors">
                    <td className="px-5 py-3.5 whitespace-nowrap font-bold text-gray-900">
                      {s.year}/{String(s.month).padStart(2, '0')}
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right font-mono text-gray-700">
                      {Number(s.emissionLimit).toFixed(2)} t
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right font-mono font-semibold text-gray-900">
                      {Number(s.verifiedEmission).toFixed(2)} t
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right font-mono">
                      {Number(s.surplus) > 0 ? (
                        <span className="text-emerald-700 font-semibold">+{Number(s.surplus).toFixed(2)} t</span>
                      ) : Number(s.deficit) > 0 ? (
                        <span className="text-red-700 font-semibold">-{Number(s.deficit).toFixed(2)} t</span>
                      ) : (
                        <span className="text-gray-400">0.00 t</span>
                      )}
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right font-bold text-emerald-700">
                      {s.creditsIssued > 0 ? `+${s.creditsIssued}` : '0'}
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right font-bold text-red-700">
                      {s.creditsRequired > 0 ? s.creditsRequired : '0'}
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-center">
                      <StatusBadge status={s.status} size="xs" />
                    </td>
                    <td className="px-5 py-3.5 whitespace-nowrap text-right space-x-2">
                      <button
                        onClick={() => handleOpenDetail(s)}
                        className="px-2.5 py-1 text-xs font-semibold rounded-lg bg-gray-100 hover:bg-gray-200 text-gray-700 transition-colors cursor-pointer"
                      >
                        Details
                      </button>
                      {(s.status === 'CREDIT_REQUIRED' || s.status === 'PARTIALLY_RESOLVED') && (
                        <Link
                          to="/credits"
                          className="px-2.5 py-1 text-xs font-semibold rounded-lg bg-red-600 hover:bg-red-700 text-white transition-colors"
                        >
                          Resolve Deficit
                        </Link>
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

      {/* Detail Modal */}
      {selectedSettlement && (
        <div className="fixed inset-0 z-50 overflow-y-auto bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-2xl border border-gray-100 space-y-5">
            <div className="flex items-center justify-between pb-3 border-b border-gray-100">
              <div className="flex items-center space-x-2">
                <span className="text-xl">⚖️</span>
                <h3 className="text-lg font-bold text-gray-900">
                  Settlement Details: {selectedSettlement.year}/{String(selectedSettlement.month).padStart(2, '0')}
                </h3>
              </div>
              <button
                onClick={() => setSelectedSettlement(null)}
                className="text-gray-400 hover:text-gray-600 text-lg cursor-pointer"
              >
                ✕
              </button>
            </div>

            <div className="space-y-3 text-xs">
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Compliance Status:</span>
                <StatusBadge status={selectedSettlement.status} size="xs" />
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Monthly Emission Allowance:</span>
                <span className="font-mono font-semibold text-gray-800">
                  {Number(selectedSettlement.emissionLimit).toFixed(4)} tonnes
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Total Verified Emissions:</span>
                <span className="font-mono font-semibold text-gray-800">
                  {Number(selectedSettlement.verifiedEmission).toFixed(4)} tonnes
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Surplus Emissions:</span>
                <span className="font-mono text-emerald-700 font-bold">
                  {Number(selectedSettlement.surplus).toFixed(4)} tonnes
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Deficit Emissions:</span>
                <span className="font-mono text-red-700 font-bold">
                  {Number(selectedSettlement.deficit).toFixed(4)} tonnes
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Credits Minted to Company:</span>
                <span className="font-bold text-emerald-700 font-mono">
                  +{selectedSettlement.creditsIssued} CCT
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Credits Required for Compliance:</span>
                <span className="font-bold text-red-700 font-mono">
                  {selectedSettlement.creditsRequired} CCT
                </span>
              </div>
              <div className="flex justify-between py-1.5 border-b border-gray-50">
                <span className="text-gray-500">Credits Retired towards Deficit:</span>
                <span className="font-bold text-blue-700 font-mono">
                  {selectedSettlement.creditsRetired || 0} CCT
                </span>
              </div>
              {selectedSettlement.settledAt && (
                <div className="flex justify-between py-1.5">
                  <span className="text-gray-500">Finalized On:</span>
                  <span className="text-gray-700 font-mono">
                    {new Date(selectedSettlement.settledAt).toLocaleString()}
                  </span>
                </div>
              )}
            </div>

            {/* Action buttons */}
            <div className="pt-3 flex items-center justify-end space-x-3 border-t border-gray-100">
              <button
                type="button"
                onClick={() => setSelectedSettlement(null)}
                className="px-4 py-2 text-xs font-semibold rounded-lg border border-gray-200 text-gray-700 hover:bg-gray-50 transition-colors cursor-pointer"
              >
                Close
              </button>
              {(selectedSettlement.status === 'CREDIT_REQUIRED' || selectedSettlement.status === 'PARTIALLY_RESOLVED') && (
                <Link
                  to="/credits"
                  className="px-4 py-2 text-xs font-semibold rounded-lg bg-red-600 hover:bg-red-700 text-white shadow-xs transition-colors"
                >
                  Retire Credits for this Deficit →
                </Link>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
