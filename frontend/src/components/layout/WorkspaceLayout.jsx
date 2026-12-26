import { Link } from 'react-router-dom';
import { useIsCompactLayout } from '../../hooks/useMediaQuery';
import { HistorySidebar } from '../sidebar/HistorySidebar';
import { IconButton } from '../ui/Button';
import { Logo } from '../ui/Logo';
import { ThemeToggle } from '../ui/ThemeToggle';
import { UserMenu } from './UserMenu';
import styles from './WorkspaceLayout.module.css';

export function WorkspaceLayout({
  sidebarOpen,
  onSidebarChange,
  onNewChat,
  activeConversationId,
  artifact,
  artifactOpen = false,
  children,
}) {
  const compact = useIsCompactLayout();
  return (
    <div
      className={styles.shell}
      data-sidebar-docked={sidebarOpen && !compact ? 'true' : 'false'}
      data-artifact-docked={artifactOpen && !compact ? 'true' : 'false'}
    >
      <a href="#workspace-main" className="skip-link">
        Skip to main content
      </a>
      <HistorySidebar
        open={sidebarOpen}
        modal={compact}
        activeConversationId={activeConversationId}
        onClose={() => onSidebarChange(false)}
        onNewChat={onNewChat}
        onNavigate={() => compact && onSidebarChange(false)}
      />
      <div className={styles.column}>
        <header className={styles.header}>
          <div className={styles.headerStart}>
            <span className={sidebarOpen ? styles.toggleHidden : styles.toggle}>
              <IconButton
                icon="sidebar"
                variant="round"
                iconSize={18}
                label="Open sidebar"
                aria-expanded={sidebarOpen}
                tabIndex={sidebarOpen ? -1 : 0}
                onClick={() => onSidebarChange(true)}
              />
            </span>
            <Link to="/chat" className={styles.brand} onClick={onNewChat}>
              <Logo size={28} withWordmark />
            </Link>
          </div>
          <div className={styles.headerEnd}>
            <ThemeToggle />
            <UserMenu />
          </div>
        </header>
        <main id="workspace-main" className={styles.main} tabIndex={-1}>
          {children}
        </main>
      </div>
      {artifact}
    </div>
  );
}
