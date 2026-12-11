import { useState, useEffect } from "react";
import { useParams, Link } from "react-router-dom";
import {
  getAdminEmissionLimits,
  createAdminEmissionLimit,
  updateAdminEmissionLimit,
  getAdminCompany,
} from "../../api/adminApi";

export default function AdminEmissionLimits() {
  const { companyId } = useParams();
  const [company, setCompany] = useState(null);
  const [limits, setLimits] = useState([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  // Modal
  const [showModal, setShowModal] = useState(false);
  const [isEditing, setIsEditing] = useState(false);
  const [editingLimit, setEditingLimit] = useState(null);
  const [formData, setFormData] = useState({
    limitTonnes: "",
    periodType: "MONTHLY",
    effectiveFrom: "",
    effectiveTo: "",
  });
  const [formError, setFormError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    fetchCompany();
    fetchLimits();
  }, [companyId, page]);

  const fetchCompany = async () => {
    try {
      const data = await getAdminCompany(companyId);
      setCompany(data);
    } catch (err) {
      console.error("Failed to load company", err);
    }
  };

  const fetchLimits = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await getAdminEmissionLimits(companyId, page, 10);
      setLimits(data.content || []);
      setTotalPages(data.totalPages || 0);
    } catch (err) {
      setError(err.response?.data?.message || "Failed to load emission limits");
    } finally {
      setLoading(false);
    }
  };

  const handleOpenCreate = () => {
    setIsEditing(false);
    setEditingLimit(null);
    setFormData({
      limitTonnes: "",
      periodType: "MONTHLY",
      effectiveFrom: new Date().toISOString().slice(0, 10),
      effectiveTo: "",
    });
    setFormError(null);
    setShowModal(true);
  };

  const handleOpenEdit = (limit) => {
    setIsEditing(true);
    setEditingLimit(limit);
    setFormData({
      limitTonnes: limit.limitTonnes || "",
      periodType: limit.periodType || "MONTHLY",
      effectiveFrom: limit.effectiveFrom
        ? limit.effectiveFrom.slice(0, 10)
        : "",
      effectiveTo: limit.effectiveTo ? limit.effectiveTo.slice(0, 10) : "",
    });
    setFormError(null);
    setShowModal(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      setSubmitting(true);
      setFormError(null);
      const payload = {
        companyId: parseInt(companyId, 10),
        limitTonnes: parseFloat(formData.limitTonnes),
        periodType: formData.periodType,
        effectiveFrom: new Date(formData.effectiveFrom).toISOString(),
        effectiveTo: formData.effectiveTo
          ? new Date(formData.effectiveTo).toISOString()
          : null,
      };

      if (isEditing) {
        await updateAdminEmissionLimit(companyId, editingLimit.id, payload);
      } else {
        await createAdminEmissionLimit(companyId, payload);
      }
      setShowModal(false);
      fetchLimits();
    } catch (err) {
      setFormError(
        err.response?.data?.message ||
          "Failed to save limit (check for date overlaps)",
      );
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="p-8 max-w-7xl mx-auto space-y-6">
      {/* Breadcrumb & Header */}
      <div>
        <div className="text-xs text-gray-500 mb-2 flex items-center space-x-2">
          <Link to="/admin/companies" className="hover:underline">
            Companies
          </Link>
          <span>/</span>
          <span className="text-gray-900 font-medium">
            {company?.name || `Company #${companyId}`}
          </span>
          <span>/</span>
          <span>Emission Limits</span>
        </div>
        <div className="flex justify-between items-center">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">
              Emission Limits for {company?.name || `Company #${companyId}`}
            </h1>
            <p className="text-sm text-gray-500 mt-1">
              Configure baseline emission limits (tonnes CO₂). Overlapping time
              periods will be rejected.
            </p>
          </div>
          <button
            onClick={handleOpenCreate}
            className="px-4 py-2.5 bg-emerald-600 hover:bg-emerald-700 text-white text-sm font-semibold rounded-lg shadow-sm transition-all"
          >
            ➕ Set Emission Limit
          </button>
        </div>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 text-red-700 p-4 rounded-lg text-sm">
          {error}
        </div>
      )}

      {/* Limits Table */}
      <div className="bg-white rounded-xl border border-gray-200 shadow-sm overflow-hidden">
        <table className="min-w-full divide-y divide-gray-200 text-left text-sm">
          <thead className="bg-gray-50 text-gray-600 font-semibold uppercase text-xs tracking-wider">
            <tr>
              <th className="px-6 py-3.5">Limit (Tonnes CO₂)</th>
              <th className="px-6 py-3.5">Period Type</th>
              <th className="px-6 py-3.5">Effective From</th>
              <th className="px-6 py-3.5">Effective To</th>
              <th className="px-6 py-3.5 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-200">
            {loading ? (
              <tr>
                <td colSpan="5" className="px-6 py-8 text-center text-gray-400">
                  Loading emission limits...
                </td>
              </tr>
            ) : limits.length === 0 ? (
              <tr>
                <td colSpan="5" className="px-6 py-8 text-center text-gray-400">
                  No emission limits configured for this company.
                </td>
              </tr>
            ) : (
              limits.map((l) => (
                <tr key={l.id} className="hover:bg-gray-50 transition-colors">
                  <td className="px-6 py-4 font-bold text-emerald-700 font-mono text-base">
                    {l.limitTonnes} t
                  </td>
                  <td className="px-6 py-4 text-gray-600">{l.periodType}</td>
                  <td className="px-6 py-4 font-mono text-xs text-gray-700">
                    {l.effectiveFrom
                      ? new Date(l.effectiveFrom).toLocaleDateString()
                      : "—"}
                  </td>
                  <td className="px-6 py-4 font-mono text-xs text-gray-700">
                    {l.effectiveTo
                      ? new Date(l.effectiveTo).toLocaleDateString()
                      : "Active Indefinitely"}
                  </td>
                  <td className="px-6 py-4 text-right">
                    <button
                      onClick={() => handleOpenEdit(l)}
                      className="text-xs font-semibold text-emerald-600 hover:text-emerald-800 underline"
                    >
                      Edit Limit
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>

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

      {/* Modal */}
      {showModal && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <h2 className="text-xl font-bold text-gray-900">
              {isEditing ? "Edit Emission Limit" : "Define New Emission Limit"}
            </h2>

            {formError && (
              <div className="bg-red-50 border border-red-200 text-red-700 p-3 rounded-lg text-xs">
                {formError}
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">
                  Limit in Tonnes CO₂
                </label>
                <input
                  type="number"
                  step="0.001"
                  required
                  value={formData.limitTonnes}
                  onChange={(e) =>
                    setFormData({ ...formData, limitTonnes: e.target.value })
                  }
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm font-mono focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                  placeholder="e.g. 150.00"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">
                  Period Type
                </label>
                <select
                  value={formData.periodType}
                  onChange={(e) =>
                    setFormData({ ...formData, periodType: e.target.value })
                  }
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm bg-white focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                >
                  <option value="MONTHLY">MONTHLY</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">
                  Effective From
                </label>
                <input
                  type="date"
                  required
                  value={formData.effectiveFrom}
                  onChange={(e) =>
                    setFormData({ ...formData, effectiveFrom: e.target.value })
                  }
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-gray-700 uppercase">
                  Effective To (Leave blank for indefinite)
                </label>
                <input
                  type="date"
                  value={formData.effectiveTo}
                  onChange={(e) =>
                    setFormData({ ...formData, effectiveTo: e.target.value })
                  }
                  className="mt-1 w-full px-3.5 py-2 border border-gray-300 rounded-lg text-sm focus:ring-2 focus:ring-emerald-500 focus:outline-none"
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
                  {submitting
                    ? "Saving..."
                    : isEditing
                      ? "Update Limit"
                      : "Save Limit"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
