import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import {
  fetchNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  type Notification,
  type NotificationType,
} from '../api/notifications';
import Mei from '../components/Mei';
import { useNotifications } from '../notifications/NotificationContext';

const PAGE_SIZE = 20;

const TYPE_BADGES: Record<NotificationType, { label: string; className: string }> = {
  DUE_IN_7_DAYS: { label: '마감 7일 전', className: '' },
  DUE_TOMORROW: { label: '내일 마감', className: 'warn' },
  OVERDUE: { label: '마감 지남', className: 'danger' },
  DOCUMENT_EXPIRING: { label: '유효기간 임박', className: 'warn' },
};

const dateFormat = new Intl.DateTimeFormat('ko-KR', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'short',
  hour: 'numeric',
  minute: '2-digit',
});

/** 서버의 LocalDateTime(타임존 없음)은 브라우저 로컬 시각으로 해석된다 */
function formatCreatedAt(createdAt: string) {
  const date = new Date(createdAt);
  return Number.isNaN(date.getTime()) ? createdAt : dateFormat.format(date);
}

function targetUrl(n: Notification): string | null {
  if (n.userVisaId === null) return null;
  return `/timeline?visa=${n.userVisaId}${n.taskId !== null ? `#task-${n.taskId}` : ''}`;
}

function errorMessage(err: unknown, fallback: string) {
  return err instanceof ApiError ? err.message : fallback;
}

export default function NotificationsPage() {
  const navigate = useNavigate();
  const { unreadCount, setUnreadCount, refresh } = useNotifications();
  const [items, setItems] = useState<Notification[] | null>(null);
  const [page, setPage] = useState(0);
  const [hasNext, setHasNext] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [markingAll, setMarkingAll] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetchNotifications(0, PAGE_SIZE)
      .then((res) => {
        setItems(res.items);
        setHasNext(res.hasNext);
        setUnreadCount(res.unreadCount);
      })
      .catch((err) => setError(errorMessage(err, '알림을 불러오지 못했습니다.')));
  }, [setUnreadCount]);

  async function handleLoadMore() {
    const next = page + 1;
    setLoadingMore(true);
    setError(null);
    try {
      const res = await fetchNotifications(next, PAGE_SIZE);
      // 그사이 새 알림이 생기면 페이지 경계가 밀려 중복될 수 있어 id로 걸러 낸다
      setItems((prev) => {
        const seen = new Set(prev?.map((n) => n.id));
        return [...(prev ?? []), ...res.items.filter((n) => !seen.has(n.id))];
      });
      setPage(next);
      setHasNext(res.hasNext);
      setUnreadCount(res.unreadCount);
    } catch (err) {
      setError(errorMessage(err, '알림을 더 불러오지 못했습니다.'));
    } finally {
      setLoadingMore(false);
    }
  }

  async function handleMarkAll() {
    setMarkingAll(true);
    setError(null);
    try {
      await markAllNotificationsRead();
      setItems((prev) => prev?.map((n) => ({ ...n, read: true })) ?? null);
      setUnreadCount(0);
    } catch (err) {
      setError(errorMessage(err, '읽음 처리하지 못했습니다.'));
    } finally {
      setMarkingAll(false);
    }
  }

  async function handleOpen(n: Notification) {
    if (!n.read) {
      try {
        const updated = await markNotificationRead(n.id);
        setItems((prev) => prev?.map((item) => (item.id === n.id ? { ...updated, read: true } : item)) ?? null);
        await refresh();
      } catch (err) {
        // 읽음 처리에 실패해도 해당 할 일로는 보내 준다
        console.error(err);
      }
    }
    const url = targetUrl(n);
    if (url) navigate(url);
  }

  if (items === null) return error ? <p className="error">{error}</p> : <p className="loading">불러오는 중…</p>;

  return (
    <section className="notifications-page">
      <div className="page-head">
        <div>
          <p className="eyebrow">{unreadCount > 0 ? `안 읽은 알림 ${unreadCount}개` : '모두 확인했어요'}</p>
          <h1 className="page-title">알림</h1>
        </div>
        {items.length > 0 && (
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            disabled={markingAll || unreadCount === 0}
            onClick={handleMarkAll}
          >
            모두 읽음
          </button>
        )}
      </div>

      {error && <p className="error">{error}</p>}

      {items.length === 0 ? (
        <div className="card empty-state">
          <Mei mood="sleepy" size={120} />
          <h2 className="card-title">아직 알림이 없어요</h2>
          <p className="card-sub">마감 7일 전, 하루 전, 마감이 지났을 때 메이가 알려 드려요.</p>
        </div>
      ) : (
        <ul className="notifications">
          {items.map((n) => {
            const badge = TYPE_BADGES[n.type];
            return (
              <li key={n.id}>
                <button type="button" className={`notification ${n.read ? '' : 'unread'}`} onClick={() => handleOpen(n)}>
                  <span className="notification-dot" aria-label={n.read ? undefined : '안 읽음'} />
                  <span className="notification-body">
                    <span className="notification-head">
                      {badge && <span className={`badge ${badge.className}`}>{badge.label}</span>}
                      <span className="notification-title">{n.title}</span>
                    </span>
                    <span className="notification-message">{n.message}</span>
                    <time className="muted notification-time" dateTime={n.createdAt}>
                      {formatCreatedAt(n.createdAt)}
                    </time>
                  </span>
                </button>
              </li>
            );
          })}
        </ul>
      )}

      {hasNext && (
        <div className="load-more">
          <button type="button" className="btn btn-secondary" disabled={loadingMore} onClick={handleLoadMore}>
            {loadingMore ? '불러오는 중…' : '더 보기'}
          </button>
        </div>
      )}
    </section>
  );
}
