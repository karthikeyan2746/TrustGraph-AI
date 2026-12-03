import { Navigate, Route, Routes } from 'react-router-dom';
import AppLayout from './layouts/AppLayout.jsx';
import ProtectedRoute from './routes/ProtectedRoute.jsx';
import { useAuth } from './context/AuthContext.jsx';
import { ROLE_HOME } from './utils/format.js';
import Login from './pages/auth/Login.jsx';
import Register from './pages/auth/Register.jsx';
import Profile from './pages/Profile.jsx';
import Dashboard from './pages/customer/Dashboard.jsx';
import Wallet from './pages/customer/Wallet.jsx';
import SendMoney from './pages/customer/SendMoney.jsx';
import Beneficiaries from './pages/customer/Beneficiaries.jsx';
import Transactions from './pages/customer/Transactions.jsx';
import TransactionDetail from './pages/customer/TransactionDetail.jsx';
import RiskAnalysis from './pages/customer/RiskAnalysis.jsx';
import Notifications from './pages/customer/Notifications.jsx';
import Security from './pages/customer/Security.jsx';
import AnalystDashboard from './pages/analyst/Dashboard.jsx';
import Investigation from './pages/analyst/Investigation.jsx';
import CaseDetail from './pages/analyst/CaseDetail.jsx';
import Network from './pages/analyst/Network.jsx';
import BeneficiaryIntel from './pages/analyst/BeneficiaryIntel.jsx';
import CaseManagement from './pages/analyst/CaseManagement.jsx';
import InvestigationHistory from './pages/analyst/History.jsx';
import AdminDashboard from './pages/admin/Dashboard.jsx';
import Users from './pages/admin/Users.jsx';
import RiskConfig from './pages/admin/RiskConfig.jsx';
import Rules from './pages/admin/Rules.jsx';
import ModelAnalytics from './pages/admin/ModelAnalytics.jsx';
import SystemMonitoring from './pages/admin/SystemMonitoring.jsx';
import AuditLogs from './pages/admin/AuditLogs.jsx';

const guard = (roles, el) => <ProtectedRoute roles={roles}>{el}</ProtectedRoute>;
function Home() { const { user, ready } = useAuth(); return !ready ? null : <Navigate to={user ? ROLE_HOME[user.role] : '/login'} replace />; }

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Home />} />
      <Route path="/login" element={<Login />} />
      <Route path="/register" element={<Register />} />
      <Route element={<ProtectedRoute><AppLayout /></ProtectedRoute>}>
        <Route path="/profile" element={<Profile />} />
        <Route path="/dashboard" element={guard(['CUSTOMER'], <Dashboard />)} />
        <Route path="/wallet" element={guard(['CUSTOMER'], <Wallet />)} />
        <Route path="/send" element={guard(['CUSTOMER'], <SendMoney />)} />
        <Route path="/beneficiaries" element={guard(['CUSTOMER'], <Beneficiaries />)} />
        <Route path="/transactions" element={guard(['CUSTOMER'], <Transactions />)} />
        <Route path="/transactions/:id" element={guard(['CUSTOMER'], <TransactionDetail />)} />
        <Route path="/transactions/:id/risk" element={guard(['CUSTOMER'], <RiskAnalysis />)} />
        <Route path="/notifications" element={guard(['CUSTOMER'], <Notifications />)} />
        <Route path="/security" element={guard(['CUSTOMER'], <Security />)} />
        <Route path="/analyst" element={guard(['FRAUD_ANALYST'], <AnalystDashboard />)} />
        <Route path="/analyst/investigation" element={guard(['FRAUD_ANALYST'], <Investigation />)} />
        <Route path="/analyst/cases" element={guard(['FRAUD_ANALYST'], <CaseManagement />)} />
        <Route path="/analyst/cases/:id" element={guard(['FRAUD_ANALYST'], <CaseDetail />)} />
        <Route path="/analyst/network" element={guard(['FRAUD_ANALYST'], <Network />)} />
        <Route path="/analyst/beneficiaries" element={guard(['FRAUD_ANALYST'], <BeneficiaryIntel />)} />
        <Route path="/analyst/history" element={guard(['FRAUD_ANALYST'], <InvestigationHistory />)} />
        <Route path="/admin" element={guard(['ADMIN'], <AdminDashboard />)} />
        <Route path="/admin/customers" element={guard(['ADMIN'], <Users role="CUSTOMER" />)} />
        <Route path="/admin/analysts" element={guard(['ADMIN'], <Users role="FRAUD_ANALYST" />)} />
        <Route path="/admin/risk-config" element={guard(['ADMIN'], <RiskConfig />)} />
        <Route path="/admin/rules" element={guard(['ADMIN'], <Rules />)} />
        <Route path="/admin/model" element={guard(['ADMIN'], <ModelAnalytics />)} />
        <Route path="/admin/system" element={guard(['ADMIN'], <SystemMonitoring />)} />
        <Route path="/admin/audit" element={guard(['ADMIN'], <AuditLogs />)} />
      </Route>
      <Route path="*" element={<Home />} />
    </Routes>
  );
}
