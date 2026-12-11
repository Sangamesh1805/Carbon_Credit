import React, { useState, useEffect, useMemo } from 'react';
import {
  AreaChart,
  Area,
  XAxis,
  YAxis,
  Tooltip,
  ResponsiveContainer,
  CartesianGrid,
} from 'recharts';
import {
  getCompanyEmissionReadings,
  getCompanyEmissionsSummary,
  getCompanyDevices,
} from '../api/companyApi';
import StatusBadge from '../components/StatusBadge';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import Pagination from '../components/Pagination';

export default function Emissions() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Summaries & Devices
  const [summary, setSummary] = useState(null);
  const [devices, setDevices] = useState([]);

  // Readings & Pagination
  const [readings, setReadings] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const pageSize = 15;

  // Filters
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [deviceFilter, setDeviceFilter] = useState('ALL');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  // Initial load for summary and devices
  useEffect(() => {
    const loadMetadata = async () => {
      try {
        const [sumRes, devRes] = await Promise.allSettled([
          getCompanyEmissionsSummary(),
          getCompanyDevices(),
        ]);
        if (sumRes.status === 'fulfilled') setSummary(sumRes.value);
        if (devRes.status === 'fulfilled') setDevices(devRes.value || []);
      } catch (err) {
        console.error('Failed to load emission metadata:', err);
      }
    };
    loadMetadata();
  }, []);

  // Fetch readings when filters or page changes
  const fetchReadings = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getCompanyEmissionReadings({
        status: statusFilter,
        deviceId: deviceFilter,
        startDate: startDate ? new Date(startDate).toISOString() : null,
        endDate: endDate ? new Date(endDate).toISOString() : null,
        page,
        size: pageSize,
      });

      setReadings(data.content || []);
      setTotalPages(data.totalPages || 1);
      setTotalElements(data.totalElements || 0);
    } catch (err) {
      console.error('Failed to fetch readings:', err);
      setError('Unable to load emission readings. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchReadings();
  }, [page, statusFilter, deviceFilter, startDate, endDate]);

  const handleResetFilters = () => {
    setStatusFilter('ALL');
    setDeviceFilter('ALL');
    setStartDate('');
    setEndDate('');
    setPage(0);
  };

  // Prepare chart data from readings (chronological order)
  const chartData = useMemo(() => {
    if (!readings || readings.length === 0) return [];
    return [...readings]
      .sort((a, b) => new Date(a.timestamp) - new Date(b.timestamp))
      .map((r) => ({
        time: new Date(r.timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        fullDate: new Date(r.timestamp).toLocaleString(),
        estimatedKg: Number(r.estimatedKgCo2 || 0),
        ppm: Number(r.co2Ppm || 0),
        status: r.validationStatus,
        deviceId: r.deviceId,
      }));
  }, [readings]);

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-8">
      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div>
          <h1 className="text-3xl font-extrabold text-gray-900 tracking-tight">Emissions Telemetry</h1>
          <p className="mt-1 text-sm text-gray-500">
            Real-time IoT emission telemetry, anomaly validation breakdown, and verified carbon emission metrics.
          </p>
        </div>

        <button
          onClick={fetchReadings}
          disabled={loading}
          className="self-start md:self-auto px-4 py-2 bg-white border border-gray-200 text-gray-700 hover:bg-gray-50 text-xs font-semibold rounded-xl shadow-xs transition-colors cursor-pointer flex items-center space-x-1.5 disabled:opacity-50"
        >
          <span>🔄</span>
          <span>Refresh Data</span>
        </button>
      </div>

      {/* Mandatory Invariant Warning Banner */}
      <div className="p-4 bg-amber-50/80 border border-amber-200 rounded-2xl flex items-start space-x-3 text-xs text-amber-900 shadow-xs">
        <span className="text-lg leading-none mt-0.5">⚠️</span>
        <div className="space-y-1">
          <p className="font-bold uppercase tracking-wider text-[11px] text-amber-800">
            Compliance Monitoring Notice: Continuous Reporting Invariant
          </p>
          <p className="text-amber-700 leading-relaxed">
            Missing telemetry readings are <strong>never treated as zero emissions</strong>. Any reporting gaps or offline hardware
            may result in settlement calculation withholding or compliance penalties.
          </p>
        </div>
      </div>

      {/* Summary KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6">
        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
          <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">
            Verified Tonnes (This Month)
          </span>
          <div className="mt-2 flex items-baseline space-x-1">
            <span className="text-2xl font-extrabold text-gray-900">
              {summary ? Number(summary.verifiedTonnes).toFixed(2) : '0.00'}
            </span>
            <span className="text-xs text-gray-500">t CO₂</span>
          </div>
          <span className="text-[11px] text-emerald-600 mt-2 block font-medium">
            {summary?.validCount || 0} valid readings accepted
          </span>
        </div>

        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
          <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">
            Duplicates Filtered
          </span>
          <div className="mt-2 flex items-baseline space-x-1">
            <span className="text-2xl font-extrabold text-amber-600">
              {summary?.duplicateCount || 0}
            </span>
            <span className="text-xs text-gray-500">records</span>
          </div>
          <span className="text-[11px] text-gray-500 mt-2 block">Identical timestamp / payload deduplicated</span>
        </div>

        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
          <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">
            Suspicious Anomalies
          </span>
          <div className="mt-2 flex items-baseline space-x-1">
            <span className="text-2xl font-extrabold text-purple-600">
              {summary?.suspiciousCount || 0}
            </span>
            <span className="text-xs text-gray-500">flagged</span>
          </div>
          <span className="text-[11px] text-gray-500 mt-2 block">Physically improbable spike or rate jump</span>
        </div>

        <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs">
          <span className="text-[11px] font-semibold text-gray-500 uppercase tracking-wider block">
            Invalid Readings
          </span>
          <div className="mt-2 flex items-baseline space-x-1">
            <span className="text-2xl font-extrabold text-red-600">
              {summary?.invalidCount || 0}
            </span>
            <span className="text-xs text-gray-500">rejected</span>
          </div>
          <span className="text-[11px] text-gray-500 mt-2 block">Out-of-range sensor readings rejected</span>
        </div>
      </div>

      {/* Chart Section */}
      <div className="bg-white rounded-2xl border border-gray-200 p-6 shadow-xs space-y-4">
        <div className="flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-gray-900">Emission Telemetry Timeline</h3>
            <p className="text-xs text-gray-500">Estimated kg CO₂ emissions per telemetry reading packet</p>
          </div>
          <span className="text-xs font-semibold px-2.5 py-1 bg-gray-100 text-gray-700 rounded-lg">
            {chartData.length} data points
          </span>
        </div>

        <div className="h-64 w-full pt-4">
          {chartData.length === 0 ? (
            <div className="h-full flex items-center justify-center text-xs text-gray-400 italic">
              No readings in current view to plot on timeline.
            </div>
          ) : (
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={chartData} margin={{ top: 10, right: 10, left: 0, bottom: 0 }}>
                <defs>
                  <linearGradient id="colorEmission" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#059669" stopOpacity={0.4} />
                    <stop offset="95%" stopColor="#059669" stopOpacity={0.0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#E5E7EB" />
                <XAxis dataKey="time" tick={{ fontSize: 11, fill: '#6B7280' }} tickLine={false} />
                <YAxis
                  tick={{ fontSize: 11, fill: '#6B7280' }}
                  tickLine={false}
                  axisLine={false}
                  unit=" kg"
                />
                <Tooltip
                  content={({ active, payload }) => {
                    if (active && payload && payload.length) {
                      const data = payload[0].payload;
                      return (
                        <div className="bg-gray-900 text-white p-3 rounded-xl shadow-xl text-xs space-y-1">
                          <p className="font-bold">{data.fullDate}</p>
                          <p className="text-emerald-400">
                            Estimated: <span className="font-semibold">{data.estimatedKg} kg CO₂</span>
                          </p>
                          <p className="text-gray-300">
                            PPM: {data.ppm} | Device: {data.deviceId}
                          </p>
                          <p className="text-gray-400">Status: {data.status}</p>
                        </div>
                      );
                    }
                    return null;
                  }}
                />
                <Area
                  type="monotone"
                  dataKey="estimatedKg"
                  stroke="#059669"
                  strokeWidth={2}
                  fillOpacity={1}
                  fill="url(#colorEmission)"
                />
              </AreaChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>

      {/* Filter Toolbar */}
      <div className="bg-white rounded-2xl border border-gray-200 p-5 shadow-xs space-y-4">
        <div className="flex items-center justify-between">
          <span className="text-xs font-bold text-gray-900 uppercase tracking-wider">Filter Readings</span>
          {(statusFilter !== 'ALL' || deviceFilter !== 'ALL' || startDate || endDate) && (
            <button
              onClick={handleResetFilters}
              className="text-xs text-emerald-600 hover:text-emerald-700 font-semibold cursor-pointer"
            >
              Reset Filters
            </button>
          )}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {/* Status filter */}
          <div>
            <label className="block text-[11px] font-semibold text-gray-500 uppercase tracking-wider mb-1.5">
              Validation Status
            </label>
            <select
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(0);
              }}
              className="w-full text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-2 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
            >
              <option value="ALL">All Statuses</option>
              <option value="VALID">VALID (Accepted)</option>
              <option value="INVALID">INVALID (Rejected)</option>
              <option value="DUPLICATE">DUPLICATE</option>
              <option value="SUSPICIOUS">SUSPICIOUS</option>
            </select>
          </div>

          {/* Device filter */}
          <div>
            <label className="block text-[11px] font-semibold text-gray-500 uppercase tracking-wider mb-1.5">
              Device Filter
            </label>
            <select
              value={deviceFilter}
              onChange={(e) => {
                setDeviceFilter(e.target.value);
                setPage(0);
              }}
              className="w-full text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-2 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
            >
              <option value="ALL">All Devices</option>
              {devices.map((d) => (
                <option key={d.id} value={d.id}>
                  {d.deviceId} - {d.name}
                </option>
              ))}
            </select>
          </div>

          {/* Start Date */}
          <div>
            <label className="block text-[11px] font-semibold text-gray-500 uppercase tracking-wider mb-1.5">
              Start Timestamp
            </label>
            <input
              type="datetime-local"
              value={startDate}
              onChange={(e) => {
                setStartDate(e.target.value);
                setPage(0);
              }}
              className="w-full text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-2 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
            />
          </div>

          {/* End Date */}
          <div>
            <label className="block text-[11px] font-semibold text-gray-500 uppercase tracking-wider mb-1.5">
              End Timestamp
            </label>
            <input
              type="datetime-local"
              value={endDate}
              onChange={(e) => {
                setEndDate(e.target.value);
                setPage(0);
              }}
              className="w-full text-xs bg-gray-50 border border-gray-200 rounded-xl px-3 py-2 text-gray-800 focus:outline-none focus:ring-2 focus:ring-emerald-500"
            />
          </div>
        </div>
      </div>

      {/* Readings Table */}
      <div className="bg-white rounded-2xl border border-gray-200 shadow-xs overflow-hidden">
        <div className="p-5 border-b border-gray-100 flex items-center justify-between">
          <div>
            <h3 className="text-base font-bold text-gray-900">Ingested Telemetry Log</h3>
            <p className="text-xs text-gray-500">Total {totalElements} readings recorded under this filter criteria</p>
          </div>
        </div>

        {error ? (
          <div className="p-8 text-center text-xs text-red-600">
            <span>{error}</span>
          </div>
        ) : loading ? (
          <div className="p-6">
            <LoadingSkeleton type="table" rows={8} cols={6} />
          </div>
        ) : readings.length === 0 ? (
          <EmptyState
            icon="🌱"
            title="No Telemetry Readings Found"
            description="No emission packets match the selected filters. Check your filter options or select All Statuses."
            actionLabel="Reset Filters"
            onAction={handleResetFilters}
            className="border-0 shadow-none"
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-gray-200 text-xs">
              <thead className="bg-gray-50">
                <tr>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Timestamp (UTC)</th>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Device ID</th>
                  <th className="px-6 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">CO₂ Concentration</th>
                  <th className="px-6 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Flow Rate</th>
                  <th className="px-6 py-3.5 text-right font-bold text-gray-600 uppercase tracking-wider">Calculated CO₂</th>
                  <th className="px-6 py-3.5 text-center font-bold text-gray-600 uppercase tracking-wider">Status</th>
                  <th className="px-6 py-3.5 text-left font-bold text-gray-600 uppercase tracking-wider">Validation Notes</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100 bg-white">
                {readings.map((r) => (
                  <tr key={r.id} className="hover:bg-gray-50/80 transition-colors">
                    <td className="px-6 py-3.5 whitespace-nowrap text-gray-600 font-mono">
                      {new Date(r.timestamp).toISOString().replace('T', ' ').substring(0, 19)}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap">
                      <span className="font-semibold text-gray-900 block">{r.deviceId}</span>
                      <span className="text-[10px] text-gray-400">{r.deviceName}</span>
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-right font-mono text-gray-800">
                      <div>{Number(r.co2Ppm).toFixed(2)} ppm</div>
                      {r.rawAdc != null && (
                        <div className="text-[10px] text-gray-400 font-mono">
                          ADC: {r.rawAdc} | {r.voltageMv} mV
                        </div>
                      )}
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-right font-mono text-gray-800">
                      {Number(r.flowRate).toFixed(2)} m³/h
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-right font-mono font-bold text-gray-900">
                      {Number(r.estimatedKgCo2).toFixed(2)} kg
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-center">
                      <StatusBadge status={r.validationStatus} size="xs" />
                    </td>
                    <td className="px-6 py-3.5 whitespace-nowrap text-gray-500 max-w-xs truncate">
                      {r.validationReason || '—'}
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
