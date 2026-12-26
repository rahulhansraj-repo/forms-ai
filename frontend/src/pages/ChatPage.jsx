import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { ChatComposer } from '../components/chat/ChatComposer';
import { MessageList } from '../components/chat/MessageList';
import { NewChatHero } from '../components/chat/NewChatHero';
import { FormPanel } from '../components/form/FormPanel';
import { WorkspaceLayout } from '../components/layout/WorkspaceLayout';
import { AmbientBackground } from '../components/ui/AmbientBackground';
import { Button } from '../components/ui/Button';
import { EmptyState, InlineError, LoadingState } from '../components/ui/Feedback';
import { useConversationList } from '../context/ConversationListContext';
import { useServices } from '../context/ServicesContext';
import { useToast } from '../context/ToastContext';
import { useConversationMessages } from '../hooks/useConversationMessages';
import { useDraftWorkspace } from '../hooks/useDraftWorkspace';
import { useIsCompactLayout } from '../hooks/useMediaQuery';
import { errorMessage, googleReturnMessage } from '../utils/messages';
import styles from './ChatPage.module.css';

export function ChatPage() {
  const { conversationId = null } = useParams();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const services = useServices();
  const conversationList = useConversationList();
  const { notify } = useToast();
  const compact = useIsCompactLayout();
  const messages = useConversationMessages(conversationId);
  const workspace = useDraftWorkspace(messages.activeDraftId);
  const composerRef = useRef(null);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [previewOpen, setPreviewOpen] = useState(() => searchParams.get('google') === 'connected');
  const [pending, setPending] = useState(null);
  const [sendError, setSendError] = useState(null);
  const [trackedConversationId, setTrackedConversationId] = useState(conversationId);
  const googleReturn = searchParams.get('google');

  if (trackedConversationId !== conversationId) {
    setTrackedConversationId(conversationId);
    if (conversationId !== messages.conversationId) {
      setPreviewOpen(false);
      setSendError(null);
    }
  }

  const openConversationDeleted = conversationId !== null && conversationList.deletions.deleted.has(conversationId);

  useEffect(() => {
    if (openConversationDeleted) {
      navigate('/chat', { replace: true });
    }
  }, [navigate, openConversationDeleted]);

  useEffect(() => {
    if (!googleReturn) {
      return;
    }
    notify(googleReturnMessage(googleReturn));
    setSearchParams({}, { replace: true });
  }, [googleReturn, notify, setSearchParams]);

  const startNewChat = useCallback(() => {
    setSidebarOpen(false);
    setPreviewOpen(false);
    navigate('/chat');
    composerRef.current?.focus();
  }, [navigate]);

  const send = async (content) => {
    setPending(content);
    setSendError(null);
    try {
      let id = messages.conversationId;
      if (!id) {
        const created = await services.conversations.create();
        id = created.id;
        messages.adopt(id);
        conversationList.upsert(created);
        navigate(`/chat/${id}`);
      }
      const result = await services.conversations.send(id, content);
      messages.append([result.userMessage, result.assistantMessage]);
      conversationList.upsert(result.conversation);
      if (result.draft) {
        messages.setActiveDraftId(result.draft.id);
        workspace.receive(result.draft);
      }
    } catch (error) {
      setSendError(errorMessage(error));
      composerRef.current?.restore(content);
    } finally {
      setPending(null);
    }
  };

  const receivePublication = (result) => {
    workspace.recordPublication(result.publication);
    if (result.message) {
      messages.append([result.message]);
    }
    if (result.message?.publishedForm) {
      notify('Your Google Form is ready. The links are in the chat.');
    }
  };

  const receiveSheetResult = (result) => {
    messages.updateSheetAction(result.action);
    if (result.message) {
      messages.append([result.message]);
    }
    if (result.message?.sheetAction?.status !== 'SUCCEEDED' || result.action.kind === 'READ') {
      return;
    }
    notify(
      result.action.kind === 'LINK'
        ? 'Google Sheet connected. The link is in the chat.'
        : 'Your Google Sheet is ready. The link is in the chat.',
    );
  };

  const hasDraft = messages.activeDraftId !== null;
  const showHero = messages.conversationId === null && pending === null;
  const openPreview = hasDraft ? () => setPreviewOpen(true) : null;

  return (
    <WorkspaceLayout
      sidebarOpen={sidebarOpen}
      onSidebarChange={setSidebarOpen}
      onNewChat={startNewChat}
      activeConversationId={messages.conversationId}
      artifactOpen={previewOpen && hasDraft}
      artifact={
        <FormPanel
          open={previewOpen && hasDraft}
          modal={compact}
          conversationId={messages.conversationId}
          workspace={workspace}
          onPublished={receivePublication}
          onClose={() => setPreviewOpen(false)}
        />
      }
    >
      {showHero ? (
        <div className={styles.heroStage}>
          <AmbientBackground />
          <div className={styles.heroContent}>
            <NewChatHero />
            {sendError ? <InlineError message={sendError} /> : null}
            <ChatComposer ref={composerRef} busy={pending !== null} onSubmit={(content) => void send(content)} />
          </div>
        </div>
      ) : (
        <div className={styles.conversation}>
          {messages.status === 'loading' ? <LoadingState label="Loading conversation…" /> : null}
          {messages.status === 'error' ? (
            <EmptyState
              title="This conversation could not be opened"
              description={messages.error ?? undefined}
              action={
                <div className={styles.errorActions}>
                  <Button variant="secondary" onClick={messages.retry}>
                    Try again
                  </Button>
                  <Button onClick={startNewChat}>New chat</Button>
                </div>
              }
            />
          ) : null}
          {messages.status === 'ready' || pending !== null ? (
            <MessageList
              messages={messages.messages}
              conversationId={messages.conversationId}
              pendingContent={pending}
              hasOlder={messages.olderCursor !== null}
              loadingOlder={messages.loadingOlder}
              onLoadOlder={() => void messages.loadOlder()}
              onShowPreview={openPreview}
              onSheetResult={receiveSheetResult}
            />
          ) : null}
          <div className={styles.dock}>
            {sendError ? <InlineError message={sendError} /> : null}
            <ChatComposer
              ref={composerRef}
              busy={pending !== null || messages.status === 'loading'}
              onSubmit={(content) => void send(content)}
              placeholder="Ask about forms or Google Sheets…"
            />
          </div>
        </div>
      )}
    </WorkspaceLayout>
  );
}
