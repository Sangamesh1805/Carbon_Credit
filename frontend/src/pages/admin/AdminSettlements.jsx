import { useState, useEffect } from 'react';
import { getAdminSettlements, triggerAdminSettlement, triggerAdminDemoSettlement, getAdminCompanies } from '../../api/adminApi';

const STATUS_COLORS = {
  SURPLUS: 'bg-emerald-100 text-emerald-800 border-emerald-200',
  CREDIT_REQUIRED: 'bg-rose-100 text-rose-800 border-rose-200',
  CALCULATED: 'bg-blue-100 text-blue-800 border-blue-200',
  ISSUED: 'bg-emerald-200 text-emerald-900 border-emerald-300',
  RESOLVED: 'bg-gray-100 text-gray-800 border-gray-200',
};

export default function AdminSettlements() {
  const [settlements, setSettlements] = useState([]);
  const [companies, setCompanies] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [companyFilter, setCompanyFilter] = useState('');
  const [yearFilter, setYearFilter] = useState('');
  const [monthFilter, setMonthFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Trigger modal
  const [showTriggerModal, setShowTriggerModal] = useState(false);
  const [triggerForm, setTriggerForm] = useState({
    companyId: '',
    year: new Date().getFullYear(),
    month: new Date().getMonth() + 1,
    isDemo: false,
  });
  const [triggering, setTriggering] = useState(false);
  const [triggerError, setTriggerError] = useState(null);
  const [triggerSuccess, setTriggerSuccess] = useState(null);

  useEffect(() => {
    fetchSettlements();
    fetchCompanies();
  }, [page, companyFilter, yearFilter, monthFilter, statusFilter]);

  const fetchCompanies = async () => {
    try {
      const data = await getAdminCompanies(0, 100);
      setCompanies(data.content || []);
    } catch (err) {
      console.error('Failed to load companies for filter', err);
    }
  };

  const fetchSettlements = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminSettlements(page, 10, companyFilter, yearFilter, monthFilter, statusFilter);
      setSettlements(data.content || []);
      setTotalPages(data.totalPages || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to fetch settlements');
    } finally {
      setLoading(false);
    }
  };

  const handleTrigger = async (e) => {
    e.preventDefault();
    try {
      setTriggering(true);
      setTriggerError(null);
      setTriggerSuccess(null);

      const compId = parseInt(triggerForm.companyId, 10);
      const yr = parseInt(triggerForm.year, 10);
      const mo = parseInt(triggerForm.month, 10);

      let res;
      if (triggerForm.isDemo) {
        res = await triggerAdminDemoSettlement(compId, yr, mo);
      } else {
        res = await triggerAdminSettlement(compId, yr, mo);
      }

      setTriggerSuccess(`Settlement completed: Status=${res.status}, Credits=${res.creditsIssued || res.creditsRequired || 0}`);
      fetchSettlements();
      setTimeout(() => {
        setShowTriggerModal(false);
        setTriggerSuccess(null);
      }, 2000);
    } catch (err) {
      setTriggerError(err.response?.data?.message || 'Failed to execute settlement calculation');
    } finally {
      setTriggering(false);
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Settlement Administration</h1>
          <p className="text-sm text-gray-500 mt-1">
            Manual settlement triggers, demo calculations, and cross-company audit ledger.
          </p>
        </div>
        <button
          onClick={() => {
            setShowTriggerModal(true);
            setTriggerError(null);
            setTriggerSuccess(null);
            setTriggerForm({
              companyId: companies[0]?.id || '',
              year: new Date().getFullYear(),
              month: new Date().getMonth() + 1,
              isDemo: false,
            });
          }}
          className="px-4 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm transition-all"
        >
          ⚡ Trigger Settlement Calculation
        </button>
      </div>

      {/* Filters */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm grid grid-cols-1 sm:grid-cols-4 gap-4 items-center">
        <select
          value={companyFilter}
          onChange={(e) => { setCompanyFilter(e.target.value); setPage(0); }}
          className="px-3 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
        >
          <option value="">All Companies</option>
          {companies.map((c) => (
            <option key={c.id} value={c.id}>{c.name}</option>
          ))}
        </select>

        <input
          type="number"
          placeholder="Year (e.g. 2026)"
          value={yearFilter}
          onChange={(e) => { setYearFilter(e.target.value); setPage(0); }}
          className="px-3 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
        />

        <input
          type="number"
          min="1"
          max="12"
          placeholder="Month (1-12)"
          value={monthFilter}
          onChange={(e) => { setMonthFilter(e.target.value); setPage(0); }}
          className="px-3 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
        />

        <select
          value={statusFilter}
          onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}
          className="px-3 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
        >
          <option value="">All Statuses</option>
          <option value="SURPLUS">SURPLUS</option>
          <option value="CREDIT_REQUIRED">CREDIT_REQUIRED</option>
          <option value="CALCULATED">CALCULATED</option>
          <option value="ISSUED">ISSUED</option>
          <option value="RESOLVED">RESOLVED</option>
        </select>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-lg text-sm">
          {error}
        </div>
      )}

      {/* Settlements Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <table className="min-w-full divide-y divide-gray-200 text-left text-sm">
          <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-xs tracking-wider">
            <tr>
              <th className="px-6 py-3.5">Company</th>
              <th className="px-6 py-3.5">Period</th>
              <th className="px-6 py-3.5">Limit (t)</th>
              <th className="px-6 py-3.5">Verified (t)</th>
              <th className="px-6 py-3.5">Delta</th>
              <th className="px-6 py-3.5">Status</th>
              <th className="px-6 py-3.5">Settled At</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  Loading settlements...
                </td>
              </tr>
            ) : settlements.length === 0 ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  No settlement records found.
                </td>
              </tr>
            ) : (
              settlements.map((s) => (
                <tr key={s.id} className="hover:bg-gray-50 transition-colors">
                  <td className="px-6 py-4 font-semibold text-gray-900">{s.companyName}</td>
                  <td className="px-6 py-4 font-mono text-gray-700">
                    {s.year}-{String(s.month).padStart(2, '0')}
                  </td>
                  <td className="px-6 py-4 font-mono text-gray-600">{s.emissionLimit}</td>
                  <td className="px-6 py-4 font-mono text-gray-600">{s.verifiedEmission}</td>
                  <td className="px-6 py-4 font-mono">
                    {s.surplus && s.surplus > 0 ? (
                      <span className="text-emerald-600 font-bold">+{s.surplus} (Surplus)</span>
                    ) : s.deficit && s.deficit > 0 ? (
                      <span className="text-rose-600 font-bold">-{s.deficit} (Deficit)</span>
                    ) : (
                      <span className="text-gray-400">0.00</span>
                    )}
                  </td>
                  <td className="px-6 py-4">
                    <span className={`px-2.5 py-1 rounded-full text-xs font-semibold border ${STATUS_COLORS[s.status] || 'bg-gray-100'}`}>
                      {s.status}
                    </span>
                  </td>
                  <td className="px-6 py-4 text-xs text-gray-500">
                    {s.settledAt ? new Date(s.settledAt).toLocaleString() : 'Pending'}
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

      {/* Trigger Modal */}
      {showTriggerModal && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <h2 className="text-xl font-bold text-gray-900">Execute Settlement Calculation</h2>

            {triggerError && (
              <div className="bg-red-50 border border-red-200 text-red-700 p-3 rounded-lg text-xs">
                {triggerError}
              </div>
            )}

            {triggerSuccess && (
              <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 p-3 rounded-lg text-xs">
                {triggerSuccess}
              </div>
            )}

            <form onSubmit={handleTrigger} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Target Company</label>
                <select
                  required
                  value={triggerForm.companyId}
                  onChange={(e) => setTriggerForm({ ...triggerForm, companyId: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                >
                  <option value="">Select company</option>
                  {companies.map((c) => (
                    <option key={c.id} value={c.id}>{c.name}</option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-gray-700 uppercase">Year</label>
                  <input
                    type="number"
                    required
                    value={triggerForm.year}
                    onChange={(e) => setTriggerForm({ ...triggerForm, year: e.target.value })}
                    className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-gray-700 uppercase">Month (1-12)</label>
                  <input
                    type="number"
                    min="1"
                    max="12"
                    required
                    value={triggerForm.month}
                    onChange={(e) => setTriggerForm({ ...triggerForm, month: e.target.value })}
                    className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  />
                </div>
              </div>

              <div className="pt-2">
                <label className="flex items-center space-x-2 text-sm text-gray-700 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={triggerForm.isDemo}
                    onChange={(e) => setTriggerForm({ ...triggerForm, isDemo: e.target.checked })}
                    className="rounded text-emerald-600 focus:ring-emerald-500"
                  />
                  <span>Run in <strong>DEMO Mode</strong> (5-minute window, requires SETTLEMENT_MODE=DEMO)</span>
                </label>
              </div>

              <div className="pt-4 flex justify-end space-x-3 border-t border-gray-100">
                <button
                  type="button"
                  onClick={() => setShowTriggerModal(false)}
                  className="px-4 py-2 border border-gray-300 rounded-lg text-sm font-semibold text-gray-700 hover:bg-gray-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={triggering}
                  className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm disabled:opacity-50"
                >
                  {triggering ? 'Calculating...' : 'Calculate Settlement'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
