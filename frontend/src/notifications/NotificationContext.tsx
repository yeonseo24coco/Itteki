import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useLocation } from 'react-router';
import { fetchUnreadCount } from '../api/notifications';
import { useAuth } from '../auth/AuthContext';

const POLL_MS = 60_000;

interface NotificationState {
  /** 로그인 전이거나 아직 모르면 0 */
  unreadCount: number;
  /** 서버에서 안 읽은 수를 다시 가져온다 */
  refresh: () => Promise<void>;
  /** 서버 응답(예: 목록의 unreadCount)으로 바로 맞춘다 */
  setUnreadCount: (count: number) => void;
}

const NotificationContext = createContext<NotificationState | null>(null);

/**
 * 헤더 종 아이콘과 알림 페이지가 함께 쓰는 "안 읽은 알림 수".
 * 로그인 직후, 라우트 이동 시, 60초마다(탭이 보일 때만) 갱신한다.
 */
export function NotificationProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const [unreadCount, setUnreadCount] = useState(0);
  const loggedIn = Boolean(user);

  const refresh = useCallback(async () => {
    if (!loggedIn) return;
    try {
      setUnreadCount(await fetchUnreadCount());
    } catch {
      // 뱃지는 부가 정보라 실패해도 조용히 넘어간다 (다음 주기에 다시 시도)
    }
  }, [loggedIn]);

  // 로그인/로그아웃, 라우트 이동
  useEffect(() => {
    if (!loggedIn) {
      setUnreadCount(0);
      return;
    }
    refresh();
  }, [loggedIn, pathname, refresh]);

  // 60초 폴링. 탭이 숨겨지면 멈추고, 다시 보이면 즉시 갱신 후 재개
  useEffect(() => {
    if (!loggedIn) return;
    let timer: number | undefined;
    const start = () => {
      if (timer === undefined) timer = window.setInterval(refresh, POLL_MS);
    };
    const stop = () => {
      window.clearInterval(timer);
      timer = undefined;
    };
    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        refresh();
        start();
      } else {
        stop();
      }
    };
    if (document.visibilityState === 'visible') start();
    document.addEventListener('visibilitychange', onVisibility);
    return () => {
      stop();
      document.removeEventListener('visibilitychange', onVisibility);
    };
  }, [loggedIn, refresh]);

  const value = useMemo(() => ({ unreadCount, refresh, setUnreadCount }), [unreadCount, refresh]);
  return <NotificationContext.Provider value={value}>{children}</NotificationContext.Provider>;
}

export function useNotifications() {
  const ctx = useContext(NotificationContext);
  if (!ctx) throw new Error('useNotifications must be used inside <NotificationProvider>');
  return ctx;
}
