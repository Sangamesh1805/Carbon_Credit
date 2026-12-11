import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';

export function getStoredUser() {
  try {
    const raw = localStorage.getItem('user');
    if (raw) return JSON.parse(raw);
  } catch (e) {
    // fallback
  }

  const token = localStorage.getItem('token');
  if (!token) return null;

  try {
    const payload = JSON.parse(atob(token.split('.')[1]));
    return {
      role: payload.role || 'COMPANY',
      email: payload.sub || payload.email,
      companyId: payload.companyId,
    };
  } catch (e) {
    return null;
  }
}

export default function ProtectedRoute({ allowedRoles = [], children }) {
  const location = useLocation();
  const token = localStorage.getItem('token');
  const user = getStoredUser();

  if (!token || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles.length > 0 && !allowedRoles.includes(user.role)) {
    // Redirect to respective home dashboard based on role
    if (user.role === 'ADMIN') {
      return <Navigate to="/admin/dashboard" replace />;
    }
    return <Navigate to="/dashboard" replace />;
  }

  return children;
}
