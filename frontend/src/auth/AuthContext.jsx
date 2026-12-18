import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi } from '../api/authApi';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [session, setSession] = useState({ user: null, clinic: null });
  const [loading, setLoading] = useState(authApi.hasSession());

  const clear = useCallback(() => setSession({ user: null, clinic: null }), []);

  // Restore the session after a page reload
  useEffect(() => {
    if (!authApi.hasSession()) return;
    authApi
      .me()
      .then((me) => setSession(me))
      .catch(clear)
      .finally(() => setLoading(false));
  }, [clear]);

  // http.js fires this when the refresh token is no longer valid
  useEffect(() => {
    window.addEventListener('auth:expired', clear);
    return () => window.removeEventListener('auth:expired', clear);
  }, [clear]);

  const login = useCallback(async (credentials) => {
    const data = await authApi.login(credentials);
    setSession({ user: data.user, clinic: data.clinic });
  }, []);

  const signup = useCallback(async (payload) => {
    const data = await authApi.signup(payload);
    setSession({ user: data.user, clinic: data.clinic });
  }, []);

  const logout = useCallback(async () => {
    await authApi.logout();
    clear();
  }, [clear]);

  const reload = useCallback(async () => setSession(await authApi.me()), []);

  const value = useMemo(() => {
    const role = session.user?.role;
    return {
      ...session,
      loading,
      login,
      signup,
      logout,
      reload,
      isAuthenticated: Boolean(session.user),
      isOwner: role === 'OWNER',
      isManager: role === 'OWNER' || role === 'ADMIN',
      isDoctor: role === 'DOCTOR',
    };
  }, [session, loading, login, signup, logout, reload]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export const useAuth = () => useContext(AuthContext);
