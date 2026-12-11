import { useState, useEffect } from 'react';
import { getAdminDevices, provisionAdminDevice, updateAdminDeviceStatus, getAdminCompanies } from '../../api/adminApi';

const STATUS_COLORS = {
  ACTIVE: 'bg-emerald-100 text-emerald-800 border-emerald-200',
  INACTIVE: 'bg-amber-100 text-amber-800 border-amber-200',
  DECOMMISSIONED: 'bg-gray-100 text-gray-800 border-gray-200',
};

const HEALTH_COLORS = {
  ONLINE: 'text-emerald-600 bg-emerald-50 border-emerald-200',
  STALE: 'text-amber-600 bg-amber-50 border-amber-200',
  OFFLINE: 'text-rose-600 bg-rose-50 border-rose-200',
};

export default function AdminDevices() {
  const [devices, setDevices] = useState([]);
  const [companies, setCompanies] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [companyFilter, setCompanyFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Provisioning Modal
  const [showModal, setShowModal] = useState(false);
  const [formData, setFormData] = useState({ deviceId: '', companyId: '', flowRate: '1.0' });
  const [formError, setFormError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  // Secret display modal (shown once)
  const [provisionResult, setProvisionResult] = useState(null);

  useEffect(() => {
    fetchDevices();
    fetchCompanies();
  }, [page, companyFilter, statusFilter]);

  const fetchCompanies = async () => {
    try {
      const data = await getAdminCompanies(0, 100);
      setCompanies(data.content || []);
    } catch (err) {
      console.error('Failed to load companies for dropdown', err);
    }
  };

  const fetchDevices = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminDevices(page, 10, companyFilter, statusFilter);
      setDevices(data.content || []);
      setTotalPages(data.totalPages || 0);
      setTotalElements(data.totalElements || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to fetch devices');
    } finally {
      setLoading(false);
    }
  };

  const handleProvision = async (e) => {
    e.preventDefault();
    try {
      setSubmitting(true);
      setFormError(null);
      const res = await provisionAdminDevice({
        deviceId: formData.deviceId.trim(),
        companyId: parseInt(formData.companyId, 10),
        flowRate: parseFloat(formData.flowRate),
      });
      setShowModal(false);
      setProvisionResult(res);
      fetchDevices();
    } catch (err) {
      setFormError(err.response?.data?.message || 'Failed to provision device');
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusChange = async (deviceId, newStatus) => {
    try {
      await updateAdminDeviceStatus(deviceId, newStatus);
      fetchDevices();
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to update device status');
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">IoT Device Provisioning & Status</h1>
          <p className="text-sm text-gray-500 mt-1">
            Total provisioned hardware devices: {totalElements}
          </p>
        </div>
        <button
          onClick={() => {
            setShowModal(true);
            setFormError(null);
            setFormData({ deviceId: '', companyId: companies[0]?.id || '', flowRate: '1.0' });
          }}
          className="px-4 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm transition-all"
        >
          ➕ Provision New Device
        </button>
      </div>

      {/* Filter Bar */}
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
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}
            className="px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="INACTIVE">INACTIVE</option>
            <option value="DECOMMISSIONED">DECOMMISSIONED</option>
          </select>
        </div>
        <button
          onClick={fetchDevices}
          className="px-3 py-2 text-xs font-semibold text-gray-600 hover:text-gray-900"
        >
          Refresh
        </button>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-lg text-sm">
          {error}
        </div>
      )}

      {/* Devices Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <table className="min-w-full divide-y divide-gray-200 text-left text-sm">
          <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-xs tracking-wider">
            <tr>
              <th className="px-6 py-3.5">Device ID</th>
              <th className="px-6 py-3.5">Company</th>
              <th className="px-6 py-3.5">Flow Rate (m³/s)</th>
              <th className="px-6 py-3.5">Status</th>
              <th className="px-6 py-3.5">Health</th>
              <th className="px-6 py-3.5">Last Seen</th>
              <th className="px-6 py-3.5 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  Loading devices...
                </td>
              </tr>
            ) : devices.length === 0 ? (
              <tr>
                <td colSpan="7" className="px-6 py-8 text-center text-gray-400">
                  No devices found.
                </td>
              </tr>
            ) : (
              devices.map((d) => (
                <tr key={d.id} className="hover:bg-gray-50 transition-colors">
                  <td className="px-6 py-4 font-mono font-semibold text-gray-900">{d.deviceId}</td>
                  <td className="px-6 py-4 text-gray-700">{d.companyName}</td>
                  <td className="px-6 py-4 font-mono text-gray-600">{d.flowRate}</td>
                  <td className="px-6 py-4">
                    <span className={`px-2.5 py-1 rounded-full text-xs font-semibold border ${STATUS_COLORS[d.status] || 'bg-gray-100'}`}>
                      {d.status}
                    </span>
                  </td>
                  <td className="px-6 py-4">
                    <span className={`px-2 py-0.5 rounded text-xs font-semibold border ${HEALTH_COLORS[d.health] || 'text-gray-500'}`}>
                      ● {d.health}
                    </span>
                  </td>
                  <td className="px-6 py-4 text-xs text-gray-500">
                    {d.lastSeenAt ? new Date(d.lastSeenAt).toLocaleString() : 'Never'}
                  </td>
                  <td className="px-6 py-4 text-right">
                    <select
                      value={d.status}
                      onChange={(e) => handleStatusChange(d.id, e.target.value)}
                      className="text-xs border border-gray-300 rounded px-2 py-1 bg-white text-gray-700"
                    >
                      <option value="ACTIVE">ACTIVE</option>
                      <option value="INACTIVE">INACTIVE</option>
                      <option value="DECOMMISSIONED">DECOMMISSIONED</option>
                    </select>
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

      {/* Provisioning Modal */}
      {showModal && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <h2 className="text-xl font-bold text-gray-900">Provision New IoT Device</h2>

            {formError && (
              <div className="bg-red-50 border border-red-200 text-red-700 p-3 rounded-lg text-xs">
                {formError}
              </div>
            )}

            <form onSubmit={handleProvision} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Device Hardware ID (Unique)</label>
                <input
                  type="text"
                  required
                  value={formData.deviceId}
                  onChange={(e) => setFormData({ ...formData, deviceId: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm font-mono focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. SENSOR-ACME-001"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Assigned Company</label>
                <select
                  required
                  value={formData.companyId}
                  onChange={(e) => setFormData({ ...formData, companyId: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                >
                  <option value="">Select a company</option>
                  {companies.map((c) => (
                    <option key={c.id} value={c.id}>{c.name}</option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Flue Gas Flow Rate (m³/s)</label>
                <input
                  type="number"
                  step="0.01"
                  required
                  value={formData.flowRate}
                  onChange={(e) => setFormData({ ...formData, flowRate: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm font-mono focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                />
              </div>

              <div className="pt-4 flex justify-end space-x-3 border-t border-gray-100">
                <button
                  type="button"
                  onClick={() => setShowModal(false)}
                  className="px-4 py-2 border border-gray-300 rounded-lg text-sm font-semibold text-gray-700 hover:bg-gray-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm disabled:opacity-50"
                >
                  {submitting ? 'Provisioning...' : 'Provision Device'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Secret One-Time Reveal Modal */}
      {provisionResult && (
        <div className="fixed inset-0 bg-black/60 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-2xl space-y-4 border-2 border-amber-400">
            <div className="flex items-center space-x-2 text-amber-600">
              <span className="text-2xl">⚠️</span>
              <h2 className="text-xl font-bold text-gray-900">One-Time Device Secret</h2>
            </div>

            <p className="text-xs text-red-600 font-semibold">
              CRITICAL: This device secret will NEVER be displayed again. Copy and securely provision it to your IoT device firmware now.
            </p>

            <div className="bg-gray-900 text-emerald-400 p-4 rounded-xl font-mono text-xs break-all select-all border border-gray-800 flex items-center justify-between">
              <span className="select-all">{provisionResult.rawDeviceSecret}</span>
              <button
                type="button"
                onClick={() => {
                  navigator.clipboard.writeText(provisionResult.rawDeviceSecret);
                }}
                className="ml-3 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white font-sans font-semibold rounded-lg text-xs cursor-pointer flex-shrink-0"
              >
                📋 Copy
              </button>
            </div>

            <div className="text-xs text-gray-500 space-y-1">
              <p>Device ID: <span className="font-mono font-semibold text-gray-800">{provisionResult.device?.deviceId}</span></p>
              <p>Assigned Company: <span className="font-semibold text-gray-800">{provisionResult.device?.companyName}</span></p>
            </div>

            <div className="pt-4 flex justify-end border-t border-gray-100">
              <button
                onClick={() => setProvisionResult(null)}
                className="px-5 py-2.5 bg-gray-900 hover:bg-black text-white text-sm font-semibold rounded-lg shadow"
              >
                I have securely saved the secret
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
