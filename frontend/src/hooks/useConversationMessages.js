import { useCallback, useEffect, useState } from 'react';
import { useServices } from '../context/ServicesContext';
import { errorMessage } from '../utils/messages';

function initialState(conversationId) {
  return {
    conversationId,
    messages: [],
    olderCursor: null,
    status: conversationId ? 'loading' : 'empty',
    error: null,
    activeDraftId: null,
  };
}

export function useConversationMessages(conversationId) {
  const { conversations } = useServices();
  const [state, setState] = useState(() => initialState(conversationId));
  const [trackedId, setTrackedId] = useState(conversationId);
  const [loadingOlder, setLoadingOlder] = useState(false);

  if (trackedId !== conversationId) {
    setTrackedId(conversationId);
    if (state.conversationId !== conversationId) {
      setState(initialState(conversationId));
    }
  }

  const loadingId = state.status === 'loading' ? state.conversationId : null;

  useEffect(() => {
    if (!loadingId) {
      return;
    }
    let active = true;
    Promise.all([conversations.get(loadingId), conversations.messages(loadingId, null)])
      .then(([detail, page]) => {
        if (active) {
          setState((current) =>
            current.conversationId === loadingId
              ? {
                  conversationId: loadingId,
                  messages: page.items,
                  olderCursor: page.nextCursor,
                  status: 'ready',
                  error: null,
                  activeDraftId: detail.activeDraftId,
                }
              : current,
          );
        }
      })
      .catch((error) => {
        if (active) {
          setState((current) =>
            current.conversationId === loadingId
              ? { ...current, status: 'error', error: errorMessage(error) }
              : current,
          );
        }
      });
    return () => {
      active = false;
    };
  }, [conversations, loadingId]);

  const loadOlder = useCallback(async () => {
    const { conversationId: id, olderCursor } = state;
    if (!id || !olderCursor || loadingOlder) {
      return;
    }
    setLoadingOlder(true);
    try {
      const page = await conversations.messages(id, olderCursor);
      setState((current) =>
        current.conversationId === id
          ? { ...current, messages: [...page.items, ...current.messages], olderCursor: page.nextCursor }
          : current,
      );
    } finally {
      setLoadingOlder(false);
    }
  }, [conversations, loadingOlder, state]);

  const append = useCallback((messages) => {
    setState((current) => ({ ...current, status: 'ready', messages: [...current.messages, ...messages] }));
  }, []);

  const updateSheetAction = useCallback((action) => {
    setState((current) => ({
      ...current,
      messages: current.messages.map((message) =>
        message.sheetAction?.id === action.id ? { ...message, sheetAction: action } : message,
      ),
    }));
  }, []);

  const adopt = useCallback((id) => {
    setState((current) => ({ ...current, conversationId: id, status: 'ready' }));
  }, []);

  const setActiveDraftId = useCallback((draftId) => {
    setState((current) => ({ ...current, activeDraftId: draftId }));
  }, []);

  const retry = useCallback(() => {
    setState((current) => (current.conversationId ? { ...current, status: 'loading', error: null } : current));
  }, []);

  return { ...state, loadingOlder, loadOlder, append, updateSheetAction, adopt, setActiveDraftId, retry };
}
