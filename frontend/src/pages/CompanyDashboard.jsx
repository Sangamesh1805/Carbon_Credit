import React, { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { useWallet } from '../context/WalletContext';
import { getCompanyEmissionsSummary, getCompanyDevices } from '../api/companyApi';
import { getCompanyCredits, getCompanySettlements } from '../api/creditApi';
import StatusBadge from '../components/StatusBadge';
import LoadingSkeleton from '../components/LoadingSkeleton';

export default function CompanyDashboard() {
  const {
    companyProfile,
    verifiedWalletAddress,
    isWalletVerified,
    formatAddress,
  } = useWallet();

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [emissionSummary, setEmissionSummary] = useState(null);
  const [creditSummary, setCreditSummary] = useState(null);
  const [devices, setDevices] = useState([]);
  const [recentSettlement, setRecentSettlement] = useState(null);

  const fetchDashboardData = async () => {
    setLoading(true);
    setError('');
    try {
      const [emissions, credits, devList, settlements] = await Promise.allSettled([
        getCompanyEmissionsSummary(),
        getCompanyCredits(),
        getCompanyDevices(),
        getCompanySettlements(),
      ]);

      if (emissions.status === 'fulfilled') setEmissionSummary(emissions.value);
      if (credits.status === 'fulfilled') setCreditSummary(credits.value);
      if (devList.status === 'fulfilled') setDevices(devList.value || []);
      if (settlements.status === 'fulfilled' && settlements.value?.content?.length > 0) {
        setRecentSettlement(settlements.value.content[0]);
      }
    } catch (err) {
      console.error('Failed to load dashboard data:', err);
      setError('Unable to load some dashboard metrics. Please refresh to try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDashboardData();
  }, []);

  const onlineDevices = devices.filter((d) => d.healthStatus === 'ONLINE').length;
  const currentMonthName = new Date().toLocaleString('default', { month: 'long', year: 'numeric' });

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <div className="flex items-center space-x-3">
            <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">
              {companyProfile?.companyName || 'Company Portal'}
            </h1>
            <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-emerald-100 text-emerald-800 border border-emerald-200">
              Active Operational Period
            </span>
          </div>
          <p className="mt-1 text-sm text-gray-500">
            Real-time emission monitoring, verified carbon allowances, and Web3 settlement ledger for {currentMonthName}.
          </p>
        </div>

        <div className="flex items-center space-x-3">
          <button
            onClick={fetchDashboardData}
            disabled={loading}
            className="px-3.5 py-2 bg-white border border-gray-200 text-gray-700 hover:bg-gray-50 text-xs font-semibold rounded-xl shadow-xs transition-colors cursor-pointer flex items-center space-x-1.5 disabled:opacity-50"
          >
            <span>🔄</span>
            <span>Refresh</span>
          </button>
          <Link
            to="/marketplace"
            className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold rounded-xl shadow-sm transition-colors"
          >
            Trade Credits →
          </Link>
        </div>
      </div>

      {error && (
        <div className="p-4 bg-amber-50 border border-amber-200 text-amber-800 rounded-xl text-xs flex items-center justify-between">
          <span>⚠️ {error}</span>
          <button onClick={fetchDashboardData} className="underline font-semibold cursor-pointer">
            Retry
          </button>
        </div>
      )}

      {/* KPI Top Cards */}
      {loading ? (
        <LoadingSkeleton type="stat" count={4} />
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
          {/* Card 1: Verified Emissions */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs relative overflow-hidden">
            <div className="flex items-center justify-between text-gray-500 mb-2">
              <span className="text-xs font-semibold uppercase tracking-wider">Verified Emissions</span>
              <span className="text-lg">🏭</span>
            </div>
            <div className="flex items-baseline space-x-2">
              <span className="text-3xl font-extrabold text-gray-900">
                {emissionSummary ? Number(emissionSummary.verifiedTonnes).toFixed(2) : '0.00'}
              </span>
              <span className="text-xs font-medium text-gray-500">t CO₂</span>
            </div>
            <div className="mt-3 flex items-center justify-between text-xs text-gray-500 border-t border-gray-100 pt-3">
              <span>Limit:</span>
              <span className="font-semibold text-gray-800">
                {emissionSummary?.hasLimit ? `${Number(emissionSummary.limitTonnes).toFixed(2)} t` : 'No limit set'}
              </span>
            </div>
          </div>

          {/* Card 2: Remaining Allowance / Deficit */}
          <div
            className={`rounded-2xl border p-6 shadow-xs relative overflow-hidden ${
              emissionSummary?.deficit
                ? 'bg-red-50/60 border-red-200'
                : 'bg-white border-gray-200'
            }`}
          >
            <div className="flex items-center justify-between text-gray-500 mb-2">
              <span className="text-xs font-semibold uppercase tracking-wider">
                {emissionSummary?.deficit ? 'Current Deficit' : 'Remaining Allowance'}
              </span>
              <span className="text-lg">{emissionSummary?.deficit ? '⚠️' : '🛡️'}</span>
            </div>
            <div className="flex items-baseline space-x-2">
              <span
                className={`text-3xl font-extrabold ${
                  emissionSummary?.deficit ? 'text-red-700' : 'text-emerald-700'
                }`}
              >
                {emissionSummary?.deficit
                  ? Number(emissionSummary.deficitTonnes).toFixed(2)
                  : Number(emissionSummary?.remainingAllowanceTonnes || 0).toFixed(2)}
              </span>
              <span className="text-xs font-medium text-gray-500">t CO₂</span>
            </div>
            <div className="mt-3 flex items-center justify-between text-xs text-gray-500 border-t border-gray-100 pt-3">
              <span>Status:</span>
              <StatusBadge status={emissionSummary?.deficit ? 'CREDIT_REQUIRED' : 'SURPLUS'} size="xs" />
            </div>
          </div>

          {/* Card 3: Credit Balance */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs relative overflow-hidden">
            <div className="flex items-center justify-between text-gray-500 mb-2">
              <span className="text-xs font-semibold uppercase tracking-wider">Available CCT</span>
              <span className="text-lg">💳</span>
            </div>
            <div className="flex items-baseline space-x-2">
              <span className="text-3xl font-extrabold text-gray-900">
                {creditSummary ? creditSummary.balance : 0}
              </span>
              <span className="text-xs font-medium text-gray-500">CCT</span>
            </div>
            <div className="mt-3 flex items-center justify-between text-xs text-gray-500 border-t border-gray-100 pt-3">
              <span>In Escrow:</span>
              <span className="font-semibold text-gray-800">{creditSummary?.escrowedBalance || 0} CCT</span>
            </div>
          </div>

          {/* Card 4: IoT Fleet Status */}
          <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs relative overflow-hidden">
            <div className="flex items-center justify-between text-gray-500 mb-2">
              <span className="text-xs font-semibold uppercase tracking-wider">IoT Monitoring Fleet</span>
              <span className="text-lg">📡</span>
            </div>
            <div className="flex items-baseline space-x-2">
              <span className="text-3xl font-extrabold text-gray-900">{devices.length}</span>
              <span className="text-xs font-medium text-gray-500">Devices</span>
            </div>
            <div className="mt-3 flex items-center justify-between text-xs text-gray-500 border-t border-gray-100 pt-3">
              <span>Online Now:</span>
              <span className="font-semibold text-emerald-700">
                {onlineDevices} / {devices.length}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* Main 4 Quadrants Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-8">
        {/* Quadrant 1: Emission Progress & Latest Reading */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-4 border-b border-gray-100">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center font-bold">
                  🌱
                </div>
                <div>
                  <h3 className="text-base font-bold text-gray-900">Monthly Emission Health</h3>
                  <p className="text-xs text-gray-500">Continuous IoT Ingestion & Invariant Validation</p>
                </div>
              </div>
              <Link
                to="/emissions"
                className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 hover:underline"
              >
                Detailed Readings →
              </Link>
            </div>

            {/* Allowance Meter */}
            <div className="mt-6 space-y-2">
              <div className="flex justify-between text-xs font-semibold">
                <span className="text-gray-600">Period Consumption</span>
                <span className={emissionSummary?.deficit ? 'text-red-600' : 'text-gray-900'}>
                  {emissionSummary?.hasLimit && Number(emissionSummary.limitTonnes) > 0
                    ? `${Math.min(
                        100,
                        (Number(emissionSummary.verifiedTonnes) / Number(emissionSummary.limitTonnes)) * 100
                      ).toFixed(1)}% of allowance`
                    : 'N/A'}
                </span>
              </div>
              <div className="w-full bg-gray-100 h-3 rounded-full overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-500 ${
                    emissionSummary?.deficit
                      ? 'bg-red-500'
                      : Number(emissionSummary?.verifiedTonnes || 0) > Number(emissionSummary?.limitTonnes || 0) * 0.8
                      ? 'bg-amber-500'
                      : 'bg-emerald-500'
                  }`}
                  style={{
                    width: `${Math.min(
                      100,
                      emissionSummary?.hasLimit && Number(emissionSummary.limitTonnes) > 0
                        ? (Number(emissionSummary.verifiedTonnes) / Number(emissionSummary.limitTonnes)) * 100
                        : 0
                    )}%`,
                  }}
                />
              </div>
            </div>

            {/* Validation Counts Breakdown */}
            <div className="grid grid-cols-4 gap-2 mt-6 pt-4 border-t border-gray-100 text-center">
              <div className="bg-gray-50 rounded-xl p-2.5">
                <span className="block text-[10px] uppercase font-semibold text-gray-500">Valid</span>
                <span className="text-sm font-bold text-emerald-700">{emissionSummary?.validCount || 0}</span>
              </div>
              <div className="bg-gray-50 rounded-xl p-2.5">
                <span className="block text-[10px] uppercase font-semibold text-gray-500">Duplicate</span>
                <span className="text-sm font-bold text-amber-700">{emissionSummary?.duplicateCount || 0}</span>
              </div>
              <div className="bg-gray-50 rounded-xl p-2.5">
                <span className="block text-[10px] uppercase font-semibold text-gray-500">Suspicious</span>
                <span className="text-sm font-bold text-purple-700">{emissionSummary?.suspiciousCount || 0}</span>
              </div>
              <div className="bg-gray-50 rounded-xl p-2.5">
                <span className="block text-[10px] uppercase font-semibold text-gray-500">Invalid</span>
                <span className="text-sm font-bold text-red-700">{emissionSummary?.invalidCount || 0}</span>
              </div>
            </div>

            {/* Latest Reading Preview */}
            <div className="mt-6 p-4 rounded-xl bg-gray-50 border border-gray-100">
              <span className="text-[11px] font-bold text-gray-500 uppercase tracking-wider block mb-2">
                Latest Telemetry Ingestion
              </span>
              {emissionSummary?.latestReading ? (
                <div className="flex items-center justify-between text-xs">
                  <div>
                    <span className="font-semibold text-gray-900 block">
                      {emissionSummary.latestReading.deviceId} ({emissionSummary.latestReading.deviceName || 'Stack'})
                    </span>
                    <span className="text-gray-500 text-[11px]">
                      {new Date(emissionSummary.latestReading.timestamp).toLocaleString()}
                    </span>
                  </div>
                  <div className="text-right">
                    <span className="font-bold text-gray-900 block">
                      {Number(emissionSummary.latestReading.estimatedKgCo2).toFixed(1)} kg CO₂
                    </span>
                    <StatusBadge status={emissionSummary.latestReading.validationStatus} size="xs" />
                  </div>
                </div>
              ) : (
                <p className="text-xs text-gray-400 italic">No emission readings recorded for this period yet.</p>
              )}
            </div>
          </div>

          <div className="pt-4">
            <Link
              to="/emissions"
              className="w-full py-2 px-4 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-xl text-center block transition-colors"
            >
              Analyze Emissions History →
            </Link>
          </div>
        </div>

        {/* Quadrant 2: Monthly Settlement & Deficit Action Center */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-4 border-b border-gray-100">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center font-bold">
                  ⚖️
                </div>
                <div>
                  <h3 className="text-base font-bold text-gray-900">Settlement Engine</h3>
                  <p className="text-xs text-gray-500">Monthly Surplus Minting & Deficit Resolution</p>
                </div>
              </div>
              <Link
                to="/settlements"
                className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 hover:underline"
              >
                All Settlements →
              </Link>
            </div>

            {/* Deficit Alert Callout */}
            {recentSettlement?.status === 'CREDIT_REQUIRED' || emissionSummary?.deficit ? (
              <div className="mt-6 p-4 rounded-xl bg-red-50 border border-red-200 text-red-900 space-y-2">
                <div className="flex items-center space-x-2">
                  <span className="text-lg">🚨</span>
                  <h4 className="font-bold text-xs uppercase tracking-wide text-red-800">
                    Deficit Resolution Required
                  </h4>
                </div>
                <p className="text-xs leading-relaxed text-red-700">
                  Your emissions exceed the allocated threshold. You must acquire and retire whole CCT credits on-chain
                  to resolve this shortfall before the compliance deadline.
                </p>
                <div className="pt-2 flex items-center space-x-3">
                  <Link
                    to="/credits"
                    className="px-3.5 py-1.5 bg-red-600 hover:bg-red-700 text-white text-xs font-semibold rounded-lg shadow-xs transition-colors"
                  >
                    Retire Credits Now
                  </Link>
                  <Link
                    to="/marketplace"
                    className="px-3.5 py-1.5 bg-white border border-red-300 text-red-700 hover:bg-red-50 text-xs font-semibold rounded-lg transition-colors"
                  >
                    Buy on Marketplace
                  </Link>
                </div>
              </div>
            ) : (
              <div className="mt-6 p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-900 space-y-1">
                <div className="flex items-center space-x-2">
                  <span className="text-lg">✅</span>
                  <h4 className="font-bold text-xs uppercase tracking-wide text-emerald-800">
                    Compliance Standing: Clean
                  </h4>
                </div>
                <p className="text-xs text-emerald-700">
                  No outstanding deficit settlements detected. Your verified emissions are within permitted limits.
                </p>
              </div>
            )}

            {/* Recent Settlement Overview */}
            <div className="mt-6 space-y-3">
              <span className="text-[11px] font-bold text-gray-500 uppercase tracking-wider block">
                Most Recent Settlement Record
              </span>
              {recentSettlement ? (
                <div className="p-4 rounded-xl bg-gray-50 border border-gray-100 space-y-2 text-xs">
                  <div className="flex items-center justify-between">
                    <span className="font-bold text-gray-900">
                      Period: {recentSettlement.year}/{recentSettlement.month}
                    </span>
                    <StatusBadge status={recentSettlement.status} size="xs" />
                  </div>
                  <div className="grid grid-cols-2 gap-2 text-gray-600 pt-1">
                    <div>
                      <span className="text-gray-400 block text-[10px]">Verified:</span>
                      <span className="font-semibold">{Number(recentSettlement.verifiedEmission).toFixed(2)} t</span>
                    </div>
                    <div>
                      <span className="text-gray-400 block text-[10px]">Limit:</span>
                      <span className="font-semibold">{Number(recentSettlement.emissionLimit).toFixed(2)} t</span>
                    </div>
                    <div>
                      <span className="text-gray-400 block text-[10px]">Credits Issued:</span>
                      <span className="font-semibold text-emerald-700">+{recentSettlement.creditsIssued} CCT</span>
                    </div>
                    <div>
                      <span className="text-gray-400 block text-[10px]">Credits Required:</span>
                      <span className="font-semibold text-red-700">{recentSettlement.creditsRequired} CCT</span>
                    </div>
                  </div>
                </div>
              ) : (
                <p className="text-xs text-gray-400 italic">No previous settlements finalized yet.</p>
              )}
            </div>
          </div>

          <div className="pt-4">
            <Link
              to="/settlements"
              className="w-full py-2 px-4 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-xl text-center block transition-colors"
            >
              View Full Settlement Ledger →
            </Link>
          </div>
        </div>

        {/* Quadrant 3: Verified Web3 Wallet & Credit Management */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-4 border-b border-gray-100">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-xl bg-purple-50 text-purple-600 flex items-center justify-center font-bold">
                  👛
                </div>
                <div>
                  <h3 className="text-base font-bold text-gray-900">Web3 Identity & Credits</h3>
                  <p className="text-xs text-gray-500">EIP-191 Cryptographic Ownership & ERC-20 Ledger</p>
                </div>
              </div>
              <Link
                to="/wallet"
                className="text-xs font-semibold text-emerald-600 hover:text-emerald-700 hover:underline"
              >
                Manage Wallet →
              </Link>
            </div>

            {/* Wallet Verification State */}
            <div className="mt-6 p-4 rounded-xl bg-gray-50 border border-gray-100 space-y-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-gray-700">Verified Ethereum Wallet:</span>
                <span
                  className={`inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                    isWalletVerified
                      ? 'bg-emerald-100 text-emerald-800'
                      : 'bg-amber-100 text-amber-800'
                  }`}
                >
                  <span
                    className={`w-1.5 h-1.5 rounded-full mr-1.5 ${
                      isWalletVerified ? 'bg-emerald-500' : 'bg-amber-500'
                    }`}
                  />
                  {isWalletVerified ? 'Verified Active' : 'Unverified'}
                </span>
              </div>
              {verifiedWalletAddress ? (
                <div className="flex items-center justify-between bg-white px-3 py-2 rounded-lg border border-gray-200">
                  <span className="font-mono text-xs font-semibold text-gray-800">
                    {formatAddress(verifiedWalletAddress)}
                  </span>
                  <a
                    href={`https://sepolia.etherscan.io/address/${verifiedWalletAddress}`}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="text-[11px] text-emerald-600 hover:underline font-medium"
                  >
                    Etherscan ↗
                  </a>
                </div>
              ) : (
                <p className="text-xs text-amber-700">
                  No verified wallet linked. Minted credits will be held in platform escrow until a wallet is verified.
                </p>
              )}
            </div>

            {/* Credit Lifecycle Stats */}
            <div className="mt-6 grid grid-cols-2 sm:grid-cols-4 gap-3 text-center">
              <div className="bg-gray-50 p-3 rounded-xl border border-gray-100">
                <span className="text-[10px] text-gray-500 font-semibold block uppercase">Earned</span>
                <span className="text-sm font-bold text-gray-900">{creditSummary?.totalEarned || 0}</span>
              </div>
              <div className="bg-gray-50 p-3 rounded-xl border border-gray-100">
                <span className="text-[10px] text-gray-500 font-semibold block uppercase">Purchased</span>
                <span className="text-sm font-bold text-gray-900">{creditSummary?.totalPurchased || 0}</span>
              </div>
              <div className="bg-gray-50 p-3 rounded-xl border border-gray-100">
                <span className="text-[10px] text-gray-500 font-semibold block uppercase">Sold</span>
                <span className="text-sm font-bold text-gray-900">{creditSummary?.totalSold || 0}</span>
              </div>
              <div className="bg-gray-50 p-3 rounded-xl border border-gray-100">
                <span className="text-[10px] text-gray-500 font-semibold block uppercase">Retired</span>
                <span className="text-sm font-bold text-emerald-700">{creditSummary?.totalRetired || 0}</span>
              </div>
            </div>
          </div>

          <div className="pt-4 flex items-center space-x-3">
            <Link
              to="/credits"
              className="flex-1 py-2 px-4 bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-semibold rounded-xl text-center transition-colors shadow-xs"
            >
              Transfer / Retire Credits
            </Link>
            <Link
              to="/transactions"
              className="py-2 px-4 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-xl text-center transition-colors"
            >
              Ledger
            </Link>
          </div>
        </div>

        {/* Quadrant 4: IoT Monitoring Fleet */}
        <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-6 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between pb-4 border-b border-gray-100">
              <div className="flex items-center space-x-3">
                <div className="w-10 h-10 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center font-bold">
                  📡
                </div>
                <div>
                  <h3 className="text-base font-bold text-gray-900">Device Fleet</h3>
                  <p className="text-xs text-gray-500">Live Telemetry Ingestion Nodes (Read-Only)</p>
                </div>
              </div>
              <span className="text-xs text-gray-400 font-medium">Secrets Protected</span>
            </div>

            {/* Devices Mini Table */}
            <div className="mt-6 space-y-3">
              {devices.length === 0 ? (
                <p className="text-xs text-gray-400 italic py-6 text-center">
                  No IoT devices registered to your company profile yet. Contact your platform administrator to enroll monitoring hardware.
                </p>
              ) : (
                devices.slice(0, 4).map((device) => (
                  <div
                    key={device.id}
                    className="p-3 bg-gray-50 hover:bg-gray-100/80 rounded-xl border border-gray-100 flex items-center justify-between text-xs transition-colors"
                  >
                    <div className="flex items-center space-x-3">
                      <div className="w-2 h-2 rounded-full bg-emerald-500" />
                      <div>
                        <span className="font-bold text-gray-900 block">{device.deviceId}</span>
                        <span className="text-gray-500 text-[11px]">{device.name}</span>
                      </div>
                    </div>
                    <div className="text-right">
                      <StatusBadge status={device.healthStatus} size="xs" />
                      <span className="block text-[10px] text-gray-400 mt-0.5">
                        {device.lastSeenAt ? `Seen ${new Date(device.lastSeenAt).toLocaleTimeString()}` : 'Never seen'}
                      </span>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>

          <div className="pt-4">
            <Link
              to="/emissions"
              className="w-full py-2 px-4 bg-gray-100 hover:bg-gray-200 text-gray-800 text-xs font-semibold rounded-xl text-center block transition-colors"
            >
              Filter Emissions by Device →
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
