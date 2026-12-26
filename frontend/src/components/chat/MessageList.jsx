import { useEffect, useLayoutEffect, useRef } from 'react';
import { Button } from '../ui/Button';
import { Icon } from '../ui/Icon';
import { Logo } from '../ui/Logo';
import { Spinner } from '../ui/Spinner';
import { PublishedFormMessage } from './PublishedFormMessage';
import { SheetActionCard, SheetResultMessage } from './SheetActionCard';
import styles from './MessageList.module.css';

const PREVIEW_INTENTS = new Set([
  'CREATE_FORM',
  'MODIFY_FORM',
  'REGENERATE_FORM',
  'ACCEPT_SUGGESTIONS',
  'CREATE_GOOGLE_FORM',
]);

function offersPreview(intent) {
  return intent !== null && PREVIEW_INTENTS.has(intent);
}

export function MessageList({
  messages,
  conversationId,
  pendingContent,
  hasOlder,
  loadingOlder,
  onLoadOlder,
  onShowPreview,
  onSheetResult,
}) {
  const scrollerRef = useRef(null);
  const sentinelRef = useRef(null);
  const previousFirstId = useRef(null);
  const previousHeight = useRef(0);
  const lastMessageId = messages[messages.length - 1]?.id ?? null;
  const firstMessageId = messages[0]?.id ?? null;

  useLayoutEffect(() => {
    const scroller = scrollerRef.current;
    if (!scroller) {
      return;
    }
    if (previousFirstId.current !== null && firstMessageId !== previousFirstId.current && previousHeight.current > 0) {
      scroller.scrollTop += scroller.scrollHeight - previousHeight.current;
    }
    previousFirstId.current = firstMessageId;
    previousHeight.current = scroller.scrollHeight;
  }, [firstMessageId]);

  useLayoutEffect(() => {
    const scroller = scrollerRef.current;
    if (scroller) {
      scroller.scrollTop = scroller.scrollHeight;
      previousHeight.current = scroller.scrollHeight;
    }
  }, [lastMessageId, pendingContent]);

  useEffect(() => {
    const sentinel = sentinelRef.current;
    const scroller = scrollerRef.current;
    if (!sentinel || !scroller || !hasOlder) {
      return;
    }
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries.some((entry) => entry.isIntersecting) && !loadingOlder) {
          previousHeight.current = scroller.scrollHeight;
          onLoadOlder();
        }
      },
      { root: scroller, rootMargin: '200px 0px 0px 0px' },
    );
    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [hasOlder, loadingOlder, onLoadOlder]);

  return (
    <div ref={scrollerRef} className={styles.scroller} tabIndex={-1}>
      <div className={styles.column} role="log" aria-label="Conversation" aria-live="polite" aria-relevant="additions">
        {hasOlder ? (
          <div ref={sentinelRef} className={styles.older}>
            {loadingOlder ? (
              <Spinner size={16} />
            ) : (
              <span className="visually-hidden">Scroll up to load older messages</span>
            )}
          </div>
        ) : null}
        {messages.map((message) => (
          <MessageItem
            key={message.id}
            message={message}
            conversationId={conversationId}
            onShowPreview={onShowPreview}
            onSheetResult={onSheetResult}
          />
        ))}
        {pendingContent !== null ? (
          <>
            <div className={styles.user}>
              <p className={styles.userBubble}>{pendingContent}</p>
            </div>
            <div className={styles.assistant} aria-label="Forms AI is thinking">
              <span className={styles.avatar}>
                <Logo size={28} decorative />
              </span>
              <span className={styles.thinking}>
                <span>Thinking</span>
                <span className={styles.dots} aria-hidden="true">
                  <span />
                  <span />
                  <span />
                </span>
              </span>
            </div>
          </>
        ) : null}
      </div>
    </div>
  );
}

function MessageItem({ message, conversationId, onShowPreview, onSheetResult }) {
  if (message.role === 'USER') {
    return (
      <div className={styles.user}>
        <p className={styles.userBubble}>{message.content}</p>
      </div>
    );
  }
  return (
    <div className={styles.assistant}>
      <span className={styles.avatar}>
        <Logo size={28} decorative />
      </span>
      <div className={styles.assistantBody}>
        <span className="visually-hidden">Forms AI said:</span>
        {message.publishedForm ? (
          <PublishedFormMessage content={message.content} form={message.publishedForm} />
        ) : message.sheetAction && message.intent === null ? (
          <SheetResultMessage content={message.content} action={message.sheetAction} />
        ) : (
          <p className={styles.assistantText}>{message.content}</p>
        )}
        {message.sheetAction && message.intent !== null ? (
          <SheetActionCard action={message.sheetAction} conversationId={conversationId} onResult={onSheetResult} />
        ) : null}
        {onShowPreview && offersPreview(message.intent) ? (
          <Button variant="secondary" size="sm" icon={<Icon name="preview" size={16} />} onClick={onShowPreview}>
            Show preview
          </Button>
        ) : null}
      </div>
    </div>
  );
}
