import React from 'react';

const STATUS_STYLES = {
  // Device & Company Health
  ONLINE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  STALE: 'bg-amber-50 text-amber-700 border-amber-200',
  OFFLINE: 'bg-red-50 text-red-700 border-red-200',
  INACTIVE: 'bg-gray-100 text-gray-700 border-gray-200',
  DECOMMISSIONED: 'bg-gray-100 text-gray-500 border-gray-300',
  SUSPENDED: 'bg-red-50 text-red-700 border-red-200',

  // Emission Validation Status
  VALID: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  INVALID: 'bg-red-50 text-red-700 border-red-200',
  DUPLICATE: 'bg-amber-50 text-amber-700 border-amber-200',
  SUSPICIOUS: 'bg-purple-50 text-purple-700 border-purple-200',

  // Settlement Status
  SURPLUS: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  CREDIT_REQUIRED: 'bg-red-50 text-red-700 border-red-200',
  ISSUED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  RESOLVED: 'bg-blue-50 text-blue-700 border-blue-200',
  PARTIALLY_RESOLVED: 'bg-amber-50 text-amber-700 border-amber-200',
  ISSUANCE_PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  ISSUANCE_FAILED: 'bg-red-50 text-red-700 border-red-200',
  PENDING: 'bg-gray-100 text-gray-700 border-gray-200',
  CALCULATED: 'bg-blue-50 text-blue-700 border-blue-200',

  // Blockchain Tx
  CONFIRMED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  FAILED: 'bg-red-50 text-red-700 border-red-200',

  // Marketplace Listing
  OPEN: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  COMPLETED: 'bg-blue-50 text-blue-700 border-blue-200',
  CANCELLED: 'bg-gray-100 text-gray-600 border-gray-300',
};

const STATUS_DOT = {
  ONLINE: 'bg-emerald-500',
  ACTIVE: 'bg-emerald-500',
  VALID: 'bg-emerald-500',
  SURPLUS: 'bg-emerald-500',
  ISSUED: 'bg-emerald-500',
  CONFIRMED: 'bg-emerald-500',
  RESOLVED: 'bg-blue-500',

  STALE: 'bg-amber-500',
  DUPLICATE: 'bg-amber-500',
  ISSUANCE_PENDING: 'bg-amber-500',
  PARTIALLY_RESOLVED: 'bg-amber-500',
  PENDING: 'bg-gray-400',

  OFFLINE: 'bg-red-500',
  INVALID: 'bg-red-500',
  CREDIT_REQUIRED: 'bg-red-500',
  ISSUANCE_FAILED: 'bg-red-500',
  FAILED: 'bg-red-500',
  SUSPENDED: 'bg-red-500',

  SUSPICIOUS: 'bg-purple-500',
};

export default function StatusBadge({ status, size = 'sm', className = '' }) {
  if (!status) return null;
  const normalized = String(status).toUpperCase();
  const style = STATUS_STYLES[normalized] || 'bg-gray-100 text-gray-700 border-gray-200';
  const dotColor = STATUS_DOT[normalized] || 'bg-gray-400';

  const sizeClasses = size === 'xs'
    ? 'text-[10px] px-2 py-0.5'
    : size === 'md'
    ? 'text-sm px-3 py-1'
    : 'text-xs px-2.5 py-0.5';

  const formattedLabel = normalized.replace(/_/g, ' ');

  return (
    <span
      className={`inline-flex items-center font-medium rounded-full border ${style} ${sizeClasses} ${className}`}
    >
      <span className={`w-1.5 h-1.5 rounded-full mr-1.5 ${dotColor}`} />
      {formattedLabel}
    </span>
  );
}
