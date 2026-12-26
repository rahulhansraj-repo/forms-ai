import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { ApiError } from '../api/apiClient';

export const DELETION_GRACE_MS = 5000;

function withEntry(current, id, entry) {
  return new Map(current).set(id, entry);
}

function withoutEntry(current, id) {
  const next = new Map(current);
  next.delete(id);
  return next;
}

export function useConversationDeletions(service, callbacks) {
  const [pending, setPending] = useState(() => new Map());
  const [deleted, setDeleted] = useState(() => new Set());
  const phases = useRef(new Map());
  const timers = useRef(new Map());
  const latestCallbacks = useRef(callbacks);

  useLayoutEffect(() => {
    latestCallbacks.current = callbacks;
  });

  const finish = useCallback((id) => {
    phases.current.delete(id);
    setPending((current) => withoutEntry(current, id));
  }, []);

  const markDeleted = useCallback((id) => {
    setDeleted((current) => new Set(current).add(id));
    latestCallbacks.current.onDeleted(id);
  }, []);

  const commit = useCallback(
    (id, deadline) => {
      timers.current.delete(id);
      if (phases.current.get(id) !== 'counting') {
        return;
      }
      phases.current.set(id, 'deleting');
      setPending((current) => withEntry(current, id, { deadline, phase: 'deleting' }));
      service
        .delete(id)
        .then(() => markDeleted(id))
        .catch((error) => {
          if (error instanceof ApiError && error.status === 404) {
            markDeleted(id);
          } else {
            latestCallbacks.current.onFailed();
          }
        })
        .finally(() => finish(id));
    },
    [finish, markDeleted, service],
  );

  const schedule = useCallback(
    (id) => {
      if (phases.current.has(id)) {
        return;
      }
      const deadline = Date.now() + DELETION_GRACE_MS;
      phases.current.set(id, 'counting');
      setPending((current) => withEntry(current, id, { deadline, phase: 'counting' }));
      timers.current.set(
        id,
        window.setTimeout(() => commit(id, deadline), DELETION_GRACE_MS),
      );
    },
    [commit],
  );

  const undo = useCallback(
    (id) => {
      if (phases.current.get(id) !== 'counting') {
        return;
      }
      window.clearTimeout(timers.current.get(id));
      timers.current.delete(id);
      finish(id);
    },
    [finish],
  );

  useEffect(() => {
    const scheduled = timers.current;
    return () => {
      scheduled.forEach((timer) => window.clearTimeout(timer));
      scheduled.clear();
    };
  }, []);

  return useMemo(() => ({ pending, deleted, schedule, undo }), [deleted, pending, schedule, undo]);
}
