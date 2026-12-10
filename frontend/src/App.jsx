import { Navigate, Route, Routes } from "react-router-dom";
import { useAuth } from "./auth";
import AuthPage from "./pages/AuthPage";
import DashboardPage from "./pages/DashboardPage";
import LedgerPage from "./pages/LedgerPage";
import TransactionsPage from "./pages/TransactionsPage";
import ConcurrencyPage from "./pages/ConcurrencyPage";
import OutboxPage from "./pages/OutboxPage";
import AppLayout from "./components/AppLayout";

function ProtectedLayout() {
  const { token } = useAuth();
  return token ? <AppLayout /> : <Navigate to="/auth" replace />;
}

export default function App() {
  const { token } = useAuth();
  return (
    <Routes>
      <Route path="/auth" element={token ? <Navigate to="/" replace /> : <AuthPage />} />
      <Route element={<ProtectedLayout />}>
        <Route path="/" element={<DashboardPage />} />
        <Route path="/transactions" element={<TransactionsPage />} />
        <Route path="/ledger" element={<LedgerPage />} />
        <Route path="/concurrency" element={<ConcurrencyPage />} />
        <Route path="/outbox" element={<OutboxPage />} />
      </Route>
      <Route path="*" element={<Navigate to={token ? "/" : "/auth"} replace />} />
    </Routes>
  );
}
