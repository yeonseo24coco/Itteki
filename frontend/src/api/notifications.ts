import { api } from './client';

/** 백엔드 notification dto 와 맞춘다. 제목·문구는 서버가 한국어로 만든다. */
export type NotificationType = 'DUE_IN_7_DAYS' | 'DUE_TOMORROW' | 'OVERDUE' | 'DOCUMENT_EXPIRING';

export interface Notification {
  id: number;
  type: NotificationType;
  title: string;
  message: string;
  /** ISO LocalDateTime (타임존 없음, 서버 로컬 시각) */
  createdAt: string;
  read: boolean;
  userVisaId: number | null;
  taskId: number | null;
  documentId: number | null;
}

export interface NotificationPage {
  items: Notification[];
  unreadCount: number;
  hasNext: boolean;
}

export const fetchNotifications = (page = 0, size = 20) =>
  api.get<NotificationPage>(`/api/notifications?page=${page}&size=${size}`);

export const fetchUnreadCount = () =>
  api.get<{ count: number }>('/api/notifications/unread-count').then((r) => r.count);

export const markNotificationRead = (id: number) => api.patch<Notification>(`/api/notifications/${id}/read`);

export const markAllNotificationsRead = () =>
  api.patch<{ updated: number }>('/api/notifications/read-all').then((r) => r.updated);
