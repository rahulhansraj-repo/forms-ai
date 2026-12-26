import { IconButton } from './Button';
import { Logo } from './Logo';
import { Spinner } from './Spinner';
import styles from './Feedback.module.css';

export function LoadingState({ label = 'Loading…', fullscreen = false }) {
  return (
    <div
      className={fullscreen ? `${styles.loading} ${styles.fullscreen}` : styles.loading}
      role="status"
      aria-live="polite"
    >
      {fullscreen ? <Logo size={56} /> : null}
      <span className={styles.loadingRow}>
        <Spinner size={16} />
        <span>{label}</span>
      </span>
    </div>
  );
}

export function EmptyState({ title, description, action, showLogo = true }) {
  return (
    <div className={styles.empty}>
      {showLogo ? <Logo size={48} decorative /> : null}
      <h2 className={styles.title}>{title}</h2>
      {description ? <p className={styles.description}>{description}</p> : null}
      {action}
    </div>
  );
}

export function InlineError({ message, action }) {
  return (
    <div className={styles.inlineError} role="alert">
      <span>{message}</span>
      {action}
    </div>
  );
}

export function Avatar({ name }) {
  const initials = name
    .split(/\s+/)
    .filter((part) => part.length > 0)
    .slice(0, 2)
    .map((part) => part.charAt(0).toUpperCase())
    .join('');
  return (
    <span className={styles.avatar} aria-hidden="true">
      {initials || '?'}
    </span>
  );
}

export function ToastViewport({ toasts, onDismiss }) {
  return (
    <div className={styles.viewport} role="status" aria-live="polite" aria-atomic="false">
      {toasts.map((toast) => (
        <div key={toast.id} className={styles.toast}>
          <span>{toast.message}</span>
          <IconButton
            icon="close"
            label="Dismiss notification"
            tooltip={false}
            iconSize={16}
            className={styles.dismiss}
            onClick={() => onDismiss(toast.id)}
          />
        </div>
      ))}
    </div>
  );
}
