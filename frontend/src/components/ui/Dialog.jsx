import { useId, useRef } from 'react';
import { createPortal } from 'react-dom';
import { useFocusTrap } from '../../hooks/useFocusTrap';
import { IconButton } from './Button';
import styles from './Dialog.module.css';

export function Modal({ open, title, onClose, children, actions }) {
  const dialogRef = useRef(null);
  const titleId = useId();
  useFocusTrap(dialogRef, open, onClose);
  if (!open) {
    return null;
  }
  return createPortal(
    <div className={styles.overlay} onMouseDown={(event) => event.target === event.currentTarget && onClose()}>
      <div
        ref={dialogRef}
        className={styles.dialog}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
      >
        <div className={styles.header}>
          <h2 id={titleId} className={styles.title}>
            {title}
          </h2>
          <IconButton icon="close" label="Close dialog" onClick={onClose} tooltip={false} />
        </div>
        <div className={styles.body}>{children}</div>
        {actions ? <div className={styles.actions}>{actions}</div> : null}
      </div>
    </div>,
    document.body,
  );
}

export function Drawer({ open, side, modal, label, onClose, className, children }) {
  const panelRef = useRef(null);
  useFocusTrap(panelRef, open && modal, onClose);
  return (
    <>
      {modal ? (
        <div
          className={[styles.backdrop, open ? styles.backdropVisible : ''].join(' ')}
          aria-hidden="true"
          onClick={onClose}
        />
      ) : null}
      <aside
        ref={panelRef}
        aria-label={label}
        aria-hidden={!open}
        inert={!open}
        role={modal ? 'dialog' : undefined}
        aria-modal={modal && open ? true : undefined}
        className={[
          styles.drawer,
          styles[side],
          open ? styles.open : '',
          modal ? styles.modal : '',
          className ?? '',
        ].join(' ')}
      >
        {children}
      </aside>
    </>
  );
}
