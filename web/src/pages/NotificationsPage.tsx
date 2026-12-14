import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getNotifications, markAllNotificationsRead, markNotificationRead } from '../api/notifications';
import type { AppNotification } from '../api/types';
import { ApiError } from '../api/client';
import { useNotifications } from '../notifications/NotificationsContext';
import { TopBar } from '../components/TopBar';
import { Spinner } from '../components/Spinner';
import { Icon } from '../components/Icon';
import { formatWhen } from '../lib/format';

/** Answers to the member's reports and requests; for admins, what waits for them. */
export default function NotificationsPage() {
  const navigate = useNavigate();
  const { refresh } = useNotifications();
  const [items, setItems] = useState<AppNotification[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    getNotifications()
      .then((n) => !cancelled && setItems(n))
      .catch((e) => !cancelled && setError(e instanceof ApiError ? e.message : 'Notificările nu au putut fi încărcate.'));
    return () => {
      cancelled = true;
    };
  }, []);

  const markLocally = (ids: number[] | 'all') =>
    setItems((current) => current?.map((n) => (ids === 'all' || ids.includes(n.id) ? { ...n, read: true } : n)) ?? null);

  const open = async (notification: AppNotification) => {
    if (!notification.read) {
      markLocally([notification.id]);
      try {
        await markNotificationRead(notification.id);
      } catch {
        /* still open it; it stays unread on the server */
      }
      refresh();
    }
    if (notification.link) navigate(notification.link);
  };

  const readAll = async () => {
    setError(null);
    try {
      await markAllNotificationsRead();
      markLocally('all');
      refresh();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Operația a eșuat.');
    }
  };

  const hasUnread = items?.some((n) => !n.read) ?? false;
  return (
    <>
      <TopBar title="Notificări" />
      <div className="content">
        {hasUnread && (
          <div className="notifications-head">
            <button type="button" className="link-button small" onClick={readAll}>
              Marchează toate ca citite
            </button>
          </div>
        )}
        {error && (
          <p className="error-banner" role="alert">
            {error}
          </p>
        )}
        {!items && !error && <Spinner />}
        {items?.length === 0 && <p className="empty-state">Nu ai notificări. Aici primești răspunsurile la raportări și cereri.</p>}
        <ul className="list notifications">
          {items?.map((n) => (
            <li key={n.id}>
              <button type="button" className={n.read ? 'notification' : 'notification unread'} onClick={() => open(n)}>
                <span className="notification-icon" aria-hidden="true">
                  <Icon name="bell" size={20} />
                </span>
                <span className="notification-text">
                  <strong>
                    {!n.read && <span className="sr-only">Necitită: </span>}
                    {n.title}
                  </strong>
                  <span>{n.body}</span>
                  <small className="muted">{formatWhen(n.createdAt)}</small>
                </span>
              </button>
            </li>
          ))}
        </ul>
      </div>
    </>
  );
}
