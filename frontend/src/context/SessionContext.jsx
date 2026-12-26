import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { useServices } from './ServicesContext';

const SessionContext = createContext(null);

export function SessionProvider({ children }) {
  const { auth, api } = useServices();
  const [state, setState] = useState({ status: 'loading', user: null, expired: false });

  useEffect(() => {
    let active = true;
    auth
      .currentUser()
      .then((user) => active && setState({ status: 'authenticated', user, expired: false }))
      .catch(() => active && setState({ status: 'anonymous', user: null, expired: false }));
    return () => {
      active = false;
    };
  }, [auth]);

  useEffect(
    () =>
      api.onSessionExpired(() =>
        setState((current) =>
          current.status === 'authenticated' ? { status: 'anonymous', user: null, expired: true } : current,
        ),
      ),
    [api],
  );

  const logIn = useCallback(
    async (request) => setState({ status: 'authenticated', user: await auth.logIn(request), expired: false }),
    [auth],
  );

  const signUp = useCallback(
    async (request) => setState({ status: 'authenticated', user: await auth.signUp(request), expired: false }),
    [auth],
  );

  const logOut = useCallback(async () => {
    await auth.logOut();
    setState({ status: 'anonymous', user: null, expired: false });
  }, [auth]);

  const replaceUser = useCallback((user) => setState((current) => ({ ...current, user })), []);

  const value = useMemo(
    () => ({ ...state, logIn, signUp, logOut, replaceUser }),
    [state, logIn, signUp, logOut, replaceUser],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession() {
  const session = useContext(SessionContext);
  if (!session) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return session;
}
