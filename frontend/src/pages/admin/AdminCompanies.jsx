import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { getAdminCompanies, createAdminCompany, updateAdminCompany, updateAdminCompanyStatus } from '../../api/adminApi';

const STATUS_COLORS = {
  ACTIVE: 'bg-emerald-100 text-emerald-800 border-emerald-200',
  PENDING: 'bg-amber-100 text-amber-800 border-amber-200',
  SUSPENDED: 'bg-rose-100 text-rose-800 border-rose-200',
  DEACTIVATED: 'bg-gray-100 text-gray-800 border-gray-200',
};

export default function AdminCompanies() {
  const [companies, setCompanies] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Modal states
  const [showModal, setShowModal] = useState(false);
  const [isEditing, setIsEditing] = useState(false);
  const [editingCompany, setEditingCompany] = useState(null);
  const [formData, setFormData] = useState({
    name: '',
    registrationNumber: '',
    industryType: '',
    contactEmail: '',
    status: 'ACTIVE',
  });
  const [formError, setFormError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    fetchCompanies();
  }, [page, statusFilter, search]);

  const fetchCompanies = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminCompanies(page, 10, statusFilter, search);
      setCompanies(data.content || []);
      setTotalPages(data.totalPages || 0);
      setTotalElements(data.totalElements || 0);
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to fetch companies');
    } finally {
      setLoading(false);
    }
  };

  const handleOpenCreate = () => {
    setIsEditing(false);
    setEditingCompany(null);
    setFormData({
      name: '',
      registrationNumber: '',
      industryType: '',
      contactEmail: '',
      status: 'ACTIVE',
    });
    setFormError(null);
    setShowModal(true);
  };

  const handleOpenEdit = (company) => {
    setIsEditing(true);
    setEditingCompany(company);
    setFormData({
      name: company.name || '',
      registrationNumber: company.registrationNumber || '',
      industryType: company.industryType || '',
      contactEmail: company.contactEmail || '',
      status: company.status || 'ACTIVE',
    });
    setFormError(null);
    setShowModal(true);
  };

  const handleSaveCompany = async (e) => {
    e.preventDefault();
    try {
      setSubmitting(true);
      setFormError(null);
      if (isEditing) {
        await updateAdminCompany(editingCompany.id, formData);
      } else {
        await createAdminCompany(formData);
      }
      setShowModal(false);
      fetchCompanies();
    } catch (err) {
      setFormError(err.response?.data?.message || 'Failed to save company');
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusChange = async (companyId, newStatus) => {
    try {
      await updateAdminCompanyStatus(companyId, newStatus);
      fetchCompanies();
    } catch (err) {
      alert(err.response?.data?.message || 'Failed to update company status');
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-6">
      {/* Title & Actions */}
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Company Management</h1>
          <p className="text-sm text-gray-500 mt-1">
            Total registered entities: {totalElements}
          </p>
        </div>
        <button
          onClick={handleOpenCreate}
          className="px-4 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm transition-all flex items-center"
        >
          <span className="mr-2">➕</span> Register Company
        </button>
      </div>

      {/* Filter Bar */}
      <div className="bg-white p-4 rounded-xl border border-gray-200 shadow-sm flex flex-col sm:flex-row gap-4 items-center justify-between">
        <div className="flex flex-1 w-full sm:w-auto gap-4">
          <input
            type="text"
            placeholder="Search by company name..."
            value={search}
            onChange={(e) => { setSearch(e.target.value); setPage(0); }}
            className="w-full sm:max-w-xs px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500"
          />
          <select
            value={statusFilter}
            onChange={(e) => { setStatusFilter(e.target.value); setPage(0); }}
            className="px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:outline-none focus:ring-2 focus:ring-emerald-500"
          >
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="PENDING">PENDING</option>
            <option value="SUSPENDED">SUSPENDED</option>
            <option value="DEACTIVATED">DEACTIVATED</option>
          </select>
        </div>
        <button
          onClick={fetchCompanies}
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

      {/* Companies Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200 text-left text-sm">
            <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-xs tracking-wider">
              <tr>
                <th className="px-6 py-3.5">Company</th>
                <th className="px-6 py-3.5">Registration #</th>
                <th className="px-6 py-3.5">Industry</th>
                <th className="px-6 py-3.5">Status</th>
                <th className="px-6 py-3.5">Verified Wallet</th>
                <th className="px-6 py-3.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {loading ? (
                <tr>
                  <td colSpan="6" className="px-6 py-8 text-center text-gray-400">
                    Loading companies...
                  </td>
                </tr>
              ) : companies.length === 0 ? (
                <tr>
                  <td colSpan="6" className="px-6 py-8 text-center text-gray-400">
                    No companies found.
                  </td>
                </tr>
              ) : (
                companies.map((c) => (
                  <tr key={c.id} className="hover:bg-gray-50 transition-colors">
                    <td className="px-6 py-4">
                      <div className="font-semibold text-gray-900">{c.name}</div>
                      <div className="text-xs text-gray-400">{c.contactEmail || 'No email provided'}</div>
                    </td>
                    <td className="px-6 py-4 font-mono text-xs text-gray-600">
                      {c.registrationNumber}
                    </td>
                    <td className="px-6 py-4 text-gray-600">
                      {c.industryType || '—'}
                    </td>
                    <td className="px-6 py-4">
                      <span className={`px-2.5 py-1 rounded-full text-xs font-semibold border ${STATUS_COLORS[c.status] || 'bg-gray-100 text-gray-700'}`}>
                        {c.status}
                      </span>
                    </td>
                    <td className="px-6 py-4">
                      {c.walletAddress ? (
                        <span className="font-mono text-xs text-emerald-700 bg-emerald-50 px-2 py-1 rounded border border-emerald-200">
                          {c.walletAddress.substring(0, 6)}...{c.walletAddress.substring(c.walletAddress.length - 4)}
                        </span>
                      ) : (
                        <span className="text-xs text-gray-400 italic">Not connected</span>
                      )}
                    </td>
                    <td className="px-6 py-4 text-right space-x-2">
                      <Link
                        to={`/admin/companies/${c.id}/users`}
                        className="text-xs font-semibold text-blue-600 hover:text-blue-800 underline"
                      >
                        Users
                      </Link>
                      <Link
                        to={`/admin/companies/${c.id}/limits`}
                        className="text-xs font-semibold text-purple-600 hover:text-purple-800 underline"
                      >
                        Limits
                      </Link>
                      <button
                        onClick={() => handleOpenEdit(c)}
                        className="text-xs font-semibold text-gray-700 hover:text-gray-900 underline"
                      >
                        Edit
                      </button>
                      <select
                        value={c.status}
                        onChange={(e) => handleStatusChange(c.id, e.target.value)}
                        className="text-xs border border-gray-300 rounded px-1.5 py-0.5 bg-white text-gray-700"
                      >
                        <option value="ACTIVE">ACTIVE</option>
                        <option value="PENDING">PENDING</option>
                        <option value="SUSPENDED">SUSPENDED</option>
                        <option value="DEACTIVATED">DEACTIVATED</option>
                      </select>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination Bar */}
        <div className="px-6 py-4 border-t border-gray-200 flex justify-between items-center text-xs text-gray-500">
          <span>
            Page {page + 1} of {Math.max(totalPages, 1)}
          </span>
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

      {/* Create / Edit Company Modal */}
      {showModal && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-2xl space-y-4">
            <h2 className="text-xl font-bold text-gray-900">
              {isEditing ? `Edit Company: ${editingCompany?.name}` : 'Register New Company'}
            </h2>

            {formError && (
              <div className="bg-red-50 border border-red-200 text-red-700 p-3 rounded-lg text-xs">
                {formError}
              </div>
            )}

            <form onSubmit={handleSaveCompany} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Company Name</label>
                <input
                  type="text"
                  required
                  value={formData.name}
                  onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. Acme Industrial Ltd"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Registration Number (Unique)</label>
                <input
                  type="text"
                  required
                  value={formData.registrationNumber}
                  onChange={(e) => setFormData({ ...formData, registrationNumber: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. REG-987654"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Industry Type</label>
                <input
                  type="text"
                  required
                  value={formData.industryType}
                  onChange={(e) => setFormData({ ...formData, industryType: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. Manufacturing, Energy, Chemical"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Contact Email</label>
                <input
                  type="email"
                  value={formData.contactEmail}
                  onChange={(e) => setFormData({ ...formData, contactEmail: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. contact@acme.com"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">Status</label>
                <select
                  value={formData.status}
                  onChange={(e) => setFormData({ ...formData, status: e.target.value })}
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                >
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="PENDING">PENDING</option>
                  <option value="SUSPENDED">SUSPENDED</option>
                  <option value="DEACTIVATED">DEACTIVATED</option>
                </select>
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
                  {submitting ? 'Saving...' : isEditing ? 'Update Company' : 'Create Company'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
