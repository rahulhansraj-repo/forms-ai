import { AmbientBackground } from '../ui/AmbientBackground';
import { Logo } from '../ui/Logo';
import { ThemeToggle } from '../ui/ThemeToggle';
import styles from './AuthLayout.module.css';

export function AuthLayout({ title, children }) {
  return (
    <div className={styles.screen}>
      <AmbientBackground />
      <div className={styles.themeControl}>
        <ThemeToggle />
      </div>
      <main className={styles.card}>
        <div className={styles.brand}>
          <Logo size={56} decorative />
          <span className={styles.wordmark}>Forms AI</span>
        </div>
        <h1 className="visually-hidden">{title}</h1>
        {children}
      </main>
    </div>
  );
}
