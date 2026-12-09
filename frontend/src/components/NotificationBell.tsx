import { Link } from 'react-router';
import { useNotifications } from '../notifications/NotificationContext';
import { BellIcon } from './Icons';

export default function NotificationBell() {
  const { unreadCount } = useNotifications();
  const label = unreadCount > 99 ? '99+' : String(unreadCount);

  return (
    <Link
      to="/notifications"
      className="bell"
      aria-label={unreadCount > 0 ? `알림, 안 읽음 ${unreadCount}개` : '알림'}
      title="알림"
    >
      <BellIcon size={24} />
      {unreadCount > 0 && (
        <span className="bell-count" aria-hidden="true">
          {label}
        </span>
      )}
    </Link>
  );
}
