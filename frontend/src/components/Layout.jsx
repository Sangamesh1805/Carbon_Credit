import React from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';

function getUser() {
  try {
    const userRaw = localStorage.getItem('user');
    if (userRaw) return JSON.parse(userRaw);
  } catch (e) {}

  const token = localStorage.getItem('token');
  if (!token) return { role: 'COMPANY' };

  try {
    const payload = JSON.parse(atob(token.split('.')[1]));
    return {
      role: payload.role || 'COMPANY',
      email: payload.sub || payload.email,
    };
  } catch (e) {
    return { role: 'COMPANY' };
  }
}

const adminNavItems = [
  { path: '/admin/dashboard', label: 'Admin Dashboard', icon: '📊' },
  { path: '/admin/companies', label: 'Company Management', icon: '🏢' },
  { path: '/admin/devices', label: 'IoT Devices', icon: '📡' },
  { path: '/admin/settlements', label: 'Settlements', icon: '⚖️' },
  { path: '/admin/blockchain', label: 'Blockchain Tx', icon: '⛓️' },
  { path: '/admin/credit-transactions', label: 'Credit Ledger', icon: '💳' },
];

const companyNavItems = [
  { path: '/dashboard', label: 'Dashboard', icon: '📊' },
  { path: '/emissions', label: 'Emissions', icon: '🌱' },
  { path: '/settlements', label: 'Settlements', icon: '⚖️' },
  { path: '/credits', label: 'Credits', icon: '💳' },
  { path: '/marketplace', label: 'Marketplace', icon: '🛒' },
  { path: '/transactions', label: 'Transactions', icon: '📜' },
  { path: '/wallet', label: 'Wallet', icon: '👛' },
];

export default function Layout() {
  const navigate = useNavigate();
  const user = getUser();
  const role = user.role || 'COMPANY';
  const navItems = role === 'ADMIN' ? adminNavItems : companyNavItems;

  const handleLogout = () => {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    navigate('/login');
  };

  return (
    <div className="flex h-screen bg-gray-100 font-sans">
      {/* Sidebar */}
      <aside className="w-64 bg-gray-900 text-white flex flex-col shadow-xl">
        <div className="p-6 border-b border-gray-800">
          <div className="flex items-center space-x-2">
            <span className="text-2xl">🌱</span>
            <div>
              <h1 className="text-lg font-bold tracking-wide">Carbon Credit</h1>
              <p className="text-xs text-emerald-400 font-semibold tracking-wider uppercase">
                {role === 'ADMIN' ? 'Admin Portal' : 'Trading Platform'}
              </p>
            </div>
          </div>
        </div>

        <nav className="flex-1 p-4 space-y-1 overflow-y-auto">
          {navItems.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              className={({ isActive }) =>
                `flex items-center px-4 py-2.5 rounded-lg text-sm font-medium transition-all ${
                  isActive
                    ? 'bg-emerald-600 text-white shadow-md shadow-emerald-900/40'
                    : 'text-gray-300 hover:bg-gray-800 hover:text-white'
                }`
              }
            >
              <span className="mr-3">{item.icon}</span>
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="p-4 border-t border-gray-800 flex items-center justify-between">
          <div className="flex flex-col truncate pr-2">
            <span className="text-xs text-gray-400 truncate">
              {user.name || user.email || 'User'}
            </span>
            <span className="text-[11px] font-medium text-gray-300">
              Role: <span className="text-emerald-400 font-bold">{role}</span>
            </span>
          </div>
          <button
            onClick={handleLogout}
            className="text-xs text-red-400 hover:text-red-300 hover:underline cursor-pointer flex-shrink-0"
          >
            Logout
          </button>
        </div>
      </aside>

      {/* Main content */}
      <main className="flex-1 overflow-y-auto bg-gray-50">
        <Outlet />
      </main>
    </div>
  );
}
