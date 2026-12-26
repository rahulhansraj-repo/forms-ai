import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';

const STORAGE_KEY = 'forms-ai.preferences';
const DEFAULT_PREFERENCES = { sendWithEnter: true, reduceMotion: false };

function readStoredPreferences() {
  try {
    const stored = JSON.parse(window.localStorage.getItem(STORAGE_KEY) ?? '{}');
    return {
      sendWithEnter:
        typeof stored.sendWithEnter === 'boolean' ? stored.sendWithEnter : DEFAULT_PREFERENCES.sendWithEnter,
      reduceMotion: typeof stored.reduceMotion === 'boolean' ? stored.reduceMotion : DEFAULT_PREFERENCES.reduceMotion,
    };
  } catch {
    return DEFAULT_PREFERENCES;
  }
}

function storePreferences(preferences) {
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(preferences));
  } catch {
    return;
  }
}

const PreferencesContext = createContext(null);

export function PreferencesProvider({ children }) {
  const [preferences, setPreferences] = useState(readStoredPreferences);

  useEffect(() => {
    document.documentElement.dataset.motion = preferences.reduceMotion ? 'reduced' : 'system';
    storePreferences(preferences);
  }, [preferences]);

  const update = useCallback((changes) => setPreferences((current) => ({ ...current, ...changes })), []);
  const value = useMemo(() => ({ ...preferences, update }), [preferences, update]);
  return <PreferencesContext.Provider value={value}>{children}</PreferencesContext.Provider>;
}

export function usePreferences() {
  const preferences = useContext(PreferencesContext);
  if (!preferences) {
    throw new Error('usePreferences must be used inside PreferencesProvider');
  }
  return preferences;
}
