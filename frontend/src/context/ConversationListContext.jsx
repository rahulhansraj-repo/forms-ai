import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react';
import { useConversationDeletions } from '../hooks/useConversationDeletions';
import { useServices } from './ServicesContext';
import { useToast } from './ToastContext';

const ConversationListContext = createContext(null);

export function ConversationListProvider({ children }) {
  const { conversations: service } = useServices();
  const { notify } = useToast();
  const [conversations, setConversations] = useState([]);
  const [status, setStatus] = useState('idle');
  const [cursor, setCursor] = useState(null);
  const inFlight = useRef(false);
  const deletions = useConversationDeletions(service, {
    onDeleted: (id) => setConversations((current) => current.filter((conversation) => conversation.id !== id)),
    onFailed: () => notify('This chat could not be deleted. It is still in your history, so you can try again.'),
  });

  const fetchPage = useCallback(
    (pageCursor) => {
      if (inFlight.current) {
        return;
      }
      inFlight.current = true;
      setStatus('loading');
      service
        .list(pageCursor)
        .then((page) => {
          setConversations((current) => mergeConversations(current, page.items));
          setCursor(page.nextCursor);
          setStatus('ready');
        })
        .catch(() => setStatus('error'))
        .finally(() => {
          inFlight.current = false;
        });
    },
    [service],
  );

  const ensureLoaded = useCallback(() => {
    if (status === 'idle' || status === 'error') {
      fetchPage(null);
    }
  }, [fetchPage, status]);

  const loadMore = useCallback(() => {
    if (cursor !== null && status === 'ready') {
      fetchPage(cursor);
    }
  }, [cursor, fetchPage, status]);

  const upsert = useCallback((conversation) => {
    setConversations((current) => [conversation, ...current.filter((existing) => existing.id !== conversation.id)]);
  }, []);

  const value = useMemo(
    () => ({ conversations, status, hasMore: cursor !== null, deletions, ensureLoaded, loadMore, upsert }),
    [conversations, status, cursor, deletions, ensureLoaded, loadMore, upsert],
  );
  return <ConversationListContext.Provider value={value}>{children}</ConversationListContext.Provider>;
}

function mergeConversations(known, page) {
  const merged = new Map();
  for (const conversation of [...known, ...page]) {
    const existing = merged.get(conversation.id);
    if (!existing || existing.updatedAt < conversation.updatedAt) {
      merged.set(conversation.id, conversation);
    }
  }
  return [...merged.values()].sort((first, second) => second.updatedAt.localeCompare(first.updatedAt));
}

export function useConversationList() {
  const list = useContext(ConversationListContext);
  if (!list) {
    throw new Error('useConversationList must be used inside ConversationListProvider');
  }
  return list;
}
