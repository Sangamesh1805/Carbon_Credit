import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import Layout from './components/Layout';
import Login from './pages/Login';
import CompanyDashboard from './pages/CompanyDashboard';
import Emissions from './pages/Emissions';
import Settlements from './pages/Settlements';
import Credits from './pages/Credits';
import Marketplace from './pages/Marketplace';
import Transactions from './pages/Transactions';
import Wallet from './pages/Wallet';
import { WalletProvider } from './context/WalletContext';
import { ToastProvider } from './components/Toast';
import ProtectedRoute, { getStoredUser } from './components/ProtectedRoute';

// Admin Pages
import AdminDashboardPage from './pages/admin/AdminDashboardPage';
import AdminCompanies from './pages/admin/AdminCompanies';
import AdminCompanyUsers from './pages/admin/AdminCompanyUsers';
import AdminDevices from './pages/admin/AdminDevices';
import AdminEmissionLimits from './pages/admin/AdminEmissionLimits';
import AdminSettlements from './pages/admin/AdminSettlements';
import AdminBlockchainTx from './pages/admin/AdminBlockchainTx';
import AdminCreditTx from './pages/admin/AdminCreditTx';

function RootRedirect() {
  const user = getStoredUser();
  if (!user) return <Navigate to="/login" replace />;
  if (user.role === 'ADMIN') return <Navigate to="/admin/dashboard" replace />;
  return <Navigate to="/dashboard" replace />;
}

export default function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <WalletProvider>
          <Routes>
            {/* Public routes */}
            <Route path="/login" element={<Login />} />
            <Route path="/" element={<RootRedirect />} />

            {/* Authenticated Layout routes */}
            <Route element={<Layout />}>
              {/* Admin routes with role guard */}
              <Route
                path="/admin"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <Navigate to="/admin/dashboard" replace />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/dashboard"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminDashboardPage />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/companies"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminCompanies />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/companies/:companyId/users"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminCompanyUsers />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/companies/:companyId/limits"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminEmissionLimits />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/devices"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminDevices />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/settlements"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminSettlements />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/blockchain"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminBlockchainTx />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/admin/credit-transactions"
                element={
                  <ProtectedRoute allowedRoles={['ADMIN']}>
                    <AdminCreditTx />
                  </ProtectedRoute>
                }
              />

              {/* Company routes with role guard */}
              <Route
                path="/dashboard"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <CompanyDashboard />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/emissions"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Emissions />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/settlements"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Settlements />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/credits"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Credits />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/marketplace"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Marketplace />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/transactions"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Transactions />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/wallet"
                element={
                  <ProtectedRoute allowedRoles={['COMPANY']}>
                    <Wallet />
                  </ProtectedRoute>
                }
              />
            </Route>

            {/* Default redirect */}
            <Route path="*" element={<Navigate to="/login" replace />} />
          </Routes>
        </WalletProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
