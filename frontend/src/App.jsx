import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { LoadingState } from './components/ui/Feedback';
import { ConversationListProvider } from './context/ConversationListContext';
import { PreferencesProvider } from './context/PreferencesContext';
import { ServicesProvider } from './context/ServicesContext';
import { SessionProvider, useSession } from './context/SessionContext';
import { ThemeProvider } from './context/ThemeContext';
import { ToastProvider } from './context/ToastContext';
import { ChatPage } from './pages/ChatPage';
import { LoginPage } from './pages/LoginPage';
import { SettingsPage } from './pages/SettingsPage';
import { SignupPage } from './pages/SignupPage';
import { ApplicationErrorBoundary, NotFoundPage } from './pages/SystemPages';

function RequireAuthentication({ children }) {
  const { status } = useSession();
  const location = useLocation();
  if (status === 'loading') {
    return <LoadingState label="Loading Forms AI…" fullscreen />;
  }
  if (status === 'anonymous') {
    return <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}` }} />;
  }
  return children;
}

function RedirectAuthenticated({ children }) {
  const { status } = useSession();
  if (status === 'loading') {
    return <LoadingState label="Loading Forms AI…" fullscreen />;
  }
  if (status === 'authenticated') {
    return <Navigate to="/chat" replace />;
  }
  return children;
}

function AppRoutes() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/chat" replace />} />
      <Route
        path="/login"
        element={
          <RedirectAuthenticated>
            <LoginPage />
          </RedirectAuthenticated>
        }
      />
      <Route
        path="/signup"
        element={
          <RedirectAuthenticated>
            <SignupPage />
          </RedirectAuthenticated>
        }
      />
      <Route
        path="/chat/:conversationId?"
        element={
          <RequireAuthentication>
            <ChatPage />
          </RequireAuthentication>
        }
      />
      <Route
        path="/settings"
        element={
          <RequireAuthentication>
            <SettingsPage />
          </RequireAuthentication>
        }
      />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}

function UserScopedProviders({ children }) {
  const { user } = useSession();
  return <ConversationListProvider key={user?.id ?? 'anonymous'}>{children}</ConversationListProvider>;
}

export function App({ services }) {
  return (
    <ApplicationErrorBoundary>
      <ServicesProvider services={services}>
        <PreferencesProvider>
          <ThemeProvider>
            <ToastProvider>
              <SessionProvider>
                <UserScopedProviders>
                  <BrowserRouter>
                    <AppRoutes />
                  </BrowserRouter>
                </UserScopedProviders>
              </SessionProvider>
            </ToastProvider>
          </ThemeProvider>
        </PreferencesProvider>
      </ServicesProvider>
    </ApplicationErrorBoundary>
  );
}
