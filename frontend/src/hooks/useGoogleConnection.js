import { useCallback, useEffect, useState } from 'react';
import { useServices } from '../context/ServicesContext';

const DISCONNECTED = {
  connected: false,
  email: null,
  connectedAt: null,
  capabilities: { forms: false, sheets: false },
};

export function useGoogleConnection() {
  const { google } = useServices();
  const [connection, setConnection] = useState(null);
  const [status, setStatus] = useState('loading');

  const refresh = useCallback(async () => {
    try {
      setConnection(await google.status());
      setStatus('ready');
    } catch {
      setStatus('error');
    }
  }, [google]);

  useEffect(() => {
    let active = true;
    google
      .status()
      .then((view) => {
        if (active) {
          setConnection(view);
          setStatus('ready');
        }
      })
      .catch(() => active && setStatus('error'));
    return () => {
      active = false;
    };
  }, [google]);

  const disconnect = useCallback(async () => {
    await google.disconnect();
    setConnection(DISCONNECTED);
  }, [google]);

  const markDisconnected = useCallback(() => setConnection(DISCONNECTED), []);

  const authorizationPath = useCallback((returnTo) => google.authorizationPath(returnTo), [google]);

  return { connection, status, refresh, disconnect, markDisconnected, authorizationPath };
}
