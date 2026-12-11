import { useState, useEffect } from 'react';
import { getAdminDashboardStats } from '../../api/adminApi';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  useEffect(() => {
    fetchStats();
  }, []);

  const fetchStats = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminDashboardStats();
      setStats(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to load dashboard metrics');
    } finally {
      setLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="p-8 flex items-center justify-center min-h-[400px]">
        <div className="text-gray-500 animate-pulse text-lg">Loading platform metrics...</div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="p-8">
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-lg flex justify-between items-center">
          <span>{error}</span>
          <button onClick={fetchStats} className="text-sm font-semibold underline hover:text-red-800">
            Retry
          </button>
        </div>
      </div>
    );
  }

  const { companies, devices, emissions, settlements, credits, blockchain } = stats || {};

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Header */}
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Admin Operational Dashboard</h1>
          <p className="text-sm text-gray-500 mt-1">Platform-wide system metrics, devices, settlements, and ledger state.</p>
        </div>
        <button
          onClick={fetchStats}
          className="px-4 py-2 bg-white border border-gray-300 rounded-lg text-sm font-medium text-gray-700 hover:bg-gray-50 shadow-sm"
        >
          🔄 Refresh
        </button>
      </div>

      {/* Top Metric Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6">
        {/* Companies */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">Total Companies</span>
            <span className="p-2 bg-emerald-50 text-emerald-600 rounded-lg text-lg">🏢</span>
          </div>
          <div className="mt-4 flex items-baseline">
            <span className="text-3xl font-extrabold text-gray-900">{companies?.total || 0}</span>
            <span className="ml-2 text-xs font-medium text-emerald-600">{companies?.active || 0} active</span>
          </div>
          <div className="mt-3 text-xs text-gray-400 flex space-x-2">
            <span>Pending: {companies?.pending || 0}</span>
            <span>•</span>
            <span>Suspended: {companies?.suspended || 0}</span>
          </div>
        </div>

        {/* Devices */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">IoT Devices</span>
            <span className="p-2 bg-blue-50 text-blue-600 rounded-lg text-lg">📡</span>
          </div>
          <div className="mt-4 flex items-baseline">
            <span className="text-3xl font-extrabold text-gray-900">{devices?.total || 0}</span>
            <span className="ml-2 text-xs font-medium text-emerald-600">{devices?.online || 0} online</span>
          </div>
          <div className="mt-3 text-xs text-gray-400 flex space-x-2">
            <span>Stale: {devices?.stale || 0}</span>
            <span>•</span>
            <span>Offline: {devices?.offline || 0}</span>
          </div>
        </div>

        {/* Emissions */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">Total Verified Emissions</span>
            <span className="p-2 bg-purple-50 text-purple-600 rounded-lg text-lg">🌱</span>
          </div>
          <div className="mt-4 flex items-baseline">
            <span className="text-3xl font-extrabold text-gray-900">{emissions?.recentEmissionTonnes || 0}</span>
            <span className="ml-2 text-xs font-medium text-gray-500">tonnes CO₂</span>
          </div>
          <div className="mt-3 text-xs text-gray-400">
            Valid: <strong className="text-emerald-600">{emissions?.validReadings || 0}</strong> • Dup: <strong className="text-amber-600">{emissions?.duplicateReadings || 0}</strong> • Susp: <strong className="text-purple-600">{emissions?.suspiciousReadings || 0}</strong> • Inval: <strong className="text-red-600">{emissions?.invalidReadings || 0}</strong>
          </div>
        </div>

        {/* Credits Issued */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <div className="flex items-center justify-between">
            <span className="text-xs font-semibold uppercase tracking-wider text-gray-500">Credits Issued / Retired</span>
            <span className="p-2 bg-amber-50 text-amber-600 rounded-lg text-lg">🪙</span>
          </div>
          <div className="mt-4 flex items-baseline">
            <span className="text-3xl font-extrabold text-emerald-600">{credits?.totalIssued || 0}</span>
            <span className="ml-2 text-xs font-medium text-red-500">/ {credits?.totalRetired || 0} ret</span>
          </div>
          <div className="mt-3 text-xs text-gray-400">
            Purchased: {credits?.totalPurchased || 0} • Sold: {credits?.totalSold || 0} • Transferred: {credits?.totalTransferred || 0}
          </div>
        </div>
      </div>

      {/* Domain Breakdown Sections */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Settlements Overview */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <h2 className="text-lg font-bold text-gray-900 mb-4 flex items-center">
            <span className="mr-2">⚖️</span> Settlements State
          </h2>
          <div className="grid grid-cols-3 gap-4">
            <div className="bg-gray-50 p-4 rounded-lg text-center">
              <span className="text-xs text-gray-500 uppercase font-semibold">Total</span>
              <p className="text-2xl font-bold text-gray-900 mt-1">{settlements?.total || 0}</p>
            </div>
            <div className="bg-emerald-50 p-4 rounded-lg text-center">
              <span className="text-xs text-emerald-700 uppercase font-semibold">Surplus</span>
              <p className="text-2xl font-bold text-emerald-700 mt-1">{settlements?.surplus || 0}</p>
            </div>
            <div className="bg-rose-50 p-4 rounded-lg text-center">
              <span className="text-xs text-rose-700 uppercase font-semibold">Deficit</span>
              <p className="text-2xl font-bold text-rose-700 mt-1">{settlements?.deficit || 0}</p>
            </div>
          </div>
          <div className="mt-4 pt-4 border-t border-gray-100 grid grid-cols-2 gap-2 text-xs text-gray-500">
            <div>Pending/Calc: <strong className="text-gray-700">{settlements?.pending || 0}</strong></div>
            <div>Issuance Pending: <strong className="text-amber-600">{settlements?.issuancePending || 0}</strong></div>
            <div>Issued: <strong className="text-emerald-600">{settlements?.issued || 0}</strong></div>
            <div>Issuance Failed: <strong className="text-red-600">{settlements?.issuanceFailed || 0}</strong></div>
            <div>Partially Resolved: <strong className="text-amber-600">{settlements?.partiallyResolved || 0}</strong></div>
            <div>Fully Resolved: <strong className="text-blue-600">{settlements?.resolved || 0}</strong></div>
          </div>
        </div>

        {/* Blockchain Status */}
        <div className="bg-white p-6 rounded-xl border border-gray-200 shadow-sm">
          <h2 className="text-lg font-bold text-gray-900 mb-4 flex items-center">
            <span className="mr-2">⛓️</span> Blockchain Transaction Pipeline
          </h2>
          <div className="grid grid-cols-3 gap-4">
            <div className="bg-emerald-50 p-4 rounded-lg text-center">
              <span className="text-xs text-emerald-700 uppercase font-semibold">Confirmed</span>
              <p className="text-2xl font-bold text-emerald-700 mt-1">{blockchain?.confirmed || 0}</p>
            </div>
            <div className="bg-amber-50 p-4 rounded-lg text-center">
              <span className="text-xs text-amber-700 uppercase font-semibold">Pending</span>
              <p className="text-2xl font-bold text-amber-700 mt-1">{blockchain?.pending || 0}</p>
            </div>
            <div className="bg-rose-50 p-4 rounded-lg text-center">
              <span className="text-xs text-rose-700 uppercase font-semibold">Failed</span>
              <p className="text-2xl font-bold text-rose-700 mt-1">{blockchain?.failed || 0}</p>
            </div>
          </div>
          <div className="mt-4 pt-4 border-t border-gray-100 text-xs text-gray-400">
            Smart contract interactions for CCT mint, burn, and transfer verification.
          </div>
        </div>
      </div>
    </div>
  );
}
