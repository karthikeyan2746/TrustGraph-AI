import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { loginRequest, logoutRequest, refreshSession, registerRequest, setAuthLostHandler } from '../services/api.js';

const Ctx = createContext(null);
export const useAuth = () => useContext(Ctx);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    setAuthLostHandler(() => setUser(null));
    refreshSession().then((d) => setUser(d.user)).catch(() => setUser(null)).finally(() => setReady(true));
  }, []);

  const login = useCallback(async (email, password) => { const d = await loginRequest(email, password); setUser(d.user); return d.user; }, []);
  const register = useCallback(async (body) => { const d = await registerRequest(body); setUser(d.user); return d.user; }, []);
  const logout = useCallback(async () => { await logoutRequest(); setUser(null); }, []);
  const updateUser = useCallback((u) => setUser(u), []);

  return <Ctx.Provider value={{ user, ready, login, register, logout, updateUser }}>{children}</Ctx.Provider>;
}
