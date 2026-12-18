import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext';
import { Loading } from '../components/ui';

/** Protects a group of routes. `roles` (optional) limits access to certain roles. */
export default function RequireAuth({ roles }) {
  const { isAuthenticated, loading, user } = useAuth();
  const location = useLocation();

  if (loading) return <Loading label="Загрузка…" />;
  if (!isAuthenticated) {
    // remember where the visitor wanted to go; login sends them back after success
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (roles && !roles.includes(user.role)) return <Navigate to="/app" replace />;
  return <Outlet />;
}
