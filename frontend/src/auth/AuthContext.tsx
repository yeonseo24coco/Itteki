import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import * as authApi from '../api/auth';
import type { SignupInput, User } from '../api/auth';
import { ApiError, setAuthListener } from '../api/client';

interface AuthState {
  /** undefined = 아직 확인 중, null = 비로그인 */
  user: User | null | undefined;
  login: (email: string, password: string) => Promise<void>;
  signup: (input: SignupInput) => Promise<void>;
  logout: () => Promise<void>;
  changePassword: (currentPassword: string, newPassword: string) => Promise<void>;
  withdraw: (password: string) => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null | undefined>(undefined);

  // API 호출 중 조용한 refresh 결과를 반영한다 (실패하면 로그아웃 상태)
  useEffect(() => {
    setAuthListener({ onRefreshed: setUser, onLost: () => setUser(null) });
    return () => setAuthListener(null);
  }, []);

  // 새로고침하면 메모리의 access token이 사라지므로, refresh 쿠키로 로그인 상태를 복원한다
  useEffect(() => {
    authApi
      .restoreSession()
      .then((session) => setUser(session.user))
      .catch((err) => {
        if (!(err instanceof ApiError && err.status === 401)) console.error(err);
        setUser(null);
      });
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    setUser((await authApi.login(email, password)).user);
  }, []);

  /** 가입 후 바로 로그인시킨다 */
  const signup = useCallback(async (input: SignupInput) => {
    await authApi.signup(input);
    setUser((await authApi.login(input.email, input.password)).user);
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } finally {
      setUser(null);
    }
  }, []);

  const changePassword = useCallback(async (currentPassword: string, newPassword: string) => {
    setUser((await authApi.changePassword(currentPassword, newPassword)).user);
  }, []);

  const withdraw = useCallback(async (password: string) => {
    await authApi.withdraw(password);
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({ user, login, signup, logout, changePassword, withdraw }),
    [user, login, signup, logout, changePassword, withdraw],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}
