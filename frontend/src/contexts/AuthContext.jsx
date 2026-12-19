import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { authApi } from '../api';
import {
  ensureCsrfToken,
  refreshCsrfToken,
  setCsrfErrorHandler,
  setUnauthorizedHandler,
} from '../api/client';
import { useToast } from './ToastContext';

const AuthContext = createContext(null);

function normalizeSessionUser(payload) {
  if (!payload) return null;
  const userObj = payload.user || payload.nguoiDung || payload;
  const id = userObj.id ?? userObj.userId ?? payload.userId;
  const role = String(userObj.role || payload.role || payload.vaiTro || '').toUpperCase();
  if (!id || !role) return null;
  return {
    id: Number(id),
    email: userObj.email || payload.email || '',
    fullName: userObj.fullName || userObj.full_name || payload.fullName || 'Học viên',
    role,
    createdAt: userObj.createdAt || userObj.created_at || payload.createdAt || null,
  };
}

export function AuthProvider({ children }) {
  const { showToast } = useToast();
  const [currentUser, setCurrentUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const currentUserRef = useRef(null);
  currentUserRef.current = currentUser;

  useEffect(() => {
    let handlingCsrfError = false;
    setUnauthorizedHandler((_path, message) => {
      if (currentUserRef.current) {
        setCurrentUser(null);
        showToast(
          'Phiên đăng nhập đã hết hạn',
          message || 'Vui lòng đăng nhập lại để tiếp tục thao tác.',
          'error'
        );
      }
    });
    setCsrfErrorHandler(async (_path, message) => {
      if (handlingCsrfError) {
        return;
      }
      handlingCsrfError = true;
      try {
        try {
          await refreshCsrfToken();
        } catch {
          // Không retry vòng lặp nếu server đang gián đoạn
        }
        if (currentUserRef.current) {
          try {
            const me = await authApi.me();
            if (me?.authenticated) {
              setCurrentUser(normalizeSessionUser(me));
              showToast(
                'Đã làm mới mã bảo mật CSRF',
                message || 'Vui lòng thực hiện lại thao tác vừa rồi.',
                'warning'
              );
              return;
            }
          } catch {
            // /api/auth/me trả 401 -> phiên đã hết hạn trên máy chủ
          }
          setCurrentUser(null);
          showToast(
            'Phiên đăng nhập đã hết hạn',
            'Phiên làm việc đã hết hạn hoặc bị vô hiệu hóa. Vui lòng đăng nhập lại.',
            'error'
          );
        }
      } finally {
        handlingCsrfError = false;
      }
    });
    return () => {
      setUnauthorizedHandler(null);
      setCsrfErrorHandler(null);
    };
  }, [showToast]);

  const refreshSession = useCallback(async () => {
    try {
      const data = await authApi.me();
      if (data?.authenticated) {
        const normalized = normalizeSessionUser(data);
        setCurrentUser(normalized);
        ensureCsrfToken().catch(() => {});
        return normalized;
      }
      setCurrentUser(null);
      return null;
    } catch {
      setCurrentUser(null);
      return null;
    } finally {
      setAuthLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshSession();
  }, [refreshSession]);

  const login = useCallback(async ({ email, password }) => {
    const data = await authApi.login({ email, password });
    const normalized = normalizeSessionUser(data);
    setCurrentUser(normalized);
    return normalized;
  }, []);

  const registerAndLogin = useCallback(async ({ email, password, fullName }) => {
    await authApi.register({ email, password, fullName });
    const data = await authApi.login({ email, password });
    const normalized = normalizeSessionUser(data);
    setCurrentUser(normalized);
    return normalized;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      // Nếu phiên trên server đã hết hạn hoặc thiếu CSRF trước đó, vẫn thoát an toàn ở phía UI
    } finally {
      setCurrentUser(null);
    }
  }, []);

  const updateUserProfileState = useCallback((updatedUser) => {
    if (!updatedUser) return;
    const normalized = normalizeSessionUser(updatedUser);
    if (normalized) {
      setCurrentUser(normalized);
    }
  }, []);

  return (
    <AuthContext.Provider
      value={{
        currentUser,
        authLoading,
        isAuthenticated: Boolean(currentUser),
        isAdmin: currentUser?.role === 'ADMIN',
        refreshSession,
        login,
        registerAndLogin,
        logout,
        updateUserProfileState,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
