import { useSyncExternalStore } from 'react';
import { usePreferences } from '../context/PreferencesContext';

function useMediaQuery(query) {
  return useSyncExternalStore(
    (onChange) => {
      const list = window.matchMedia(query);
      list.addEventListener('change', onChange);
      return () => list.removeEventListener('change', onChange);
    },
    () => window.matchMedia(query).matches,
    () => false,
  );
}

export function useIsCompactLayout() {
  return useMediaQuery('(max-width: 1023px)');
}

export function usePrefersDarkScheme() {
  return useMediaQuery('(prefers-color-scheme: dark)');
}

export function useReducedMotion() {
  const { reduceMotion } = usePreferences();
  const systemPrefersReduced = useMediaQuery('(prefers-reduced-motion: reduce)');
  return reduceMotion || systemPrefersReduced;
}
