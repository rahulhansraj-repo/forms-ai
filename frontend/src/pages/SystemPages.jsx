import { Component } from 'react';
import { Link } from 'react-router-dom';
import { AmbientBackground } from '../components/ui/AmbientBackground';
import { buttonClassName } from '../components/ui/Button';
import { Logo } from '../components/ui/Logo';
import styles from './SystemPages.module.css';

function SystemScreen({ code, title, description, action }) {
  return (
    <div className={styles.screen}>
      <AmbientBackground />
      <main className={styles.card}>
        <Logo size={48} decorative />
        <p className={styles.code}>{code}</p>
        <h1 className={styles.title}>{title}</h1>
        <p className={styles.description}>{description}</p>
        {action}
      </main>
    </div>
  );
}

export function NotFoundPage() {
  return (
    <SystemScreen
      code="404"
      title="Page not found"
      description="The page you are looking for does not exist or was moved."
      action={
        <Link to="/chat" className={buttonClassName({ block: true })}>
          Back to Forms AI
        </Link>
      }
    />
  );
}

function ServerErrorPage() {
  return (
    <SystemScreen
      code="500"
      title="Something went wrong"
      description="Forms AI ran into an unexpected problem. Your drafts are safe."
      action={
        <a href="/chat" className={buttonClassName({ block: true })}>
          Reload Forms AI
        </a>
      }
    />
  );
}

export class ApplicationErrorBoundary extends Component {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    return this.state.failed ? <ServerErrorPage /> : this.props.children;
  }
}
