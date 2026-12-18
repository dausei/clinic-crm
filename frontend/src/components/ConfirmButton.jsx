import { useState } from 'react';

/** Two-step destructive button: first click asks "sure?", second click does it. No browser dialogs. */
export default function ConfirmButton({ children, onConfirm, confirmLabel = 'Да, удалить', className = 'btn danger', disabled }) {
  const [asking, setAsking] = useState(false);
  const [busy, setBusy] = useState(false);

  if (!asking) {
    return (
      <button type="button" className={className} disabled={disabled} onClick={() => setAsking(true)}>
        {children}
      </button>
    );
  }
  return (
    <span className="confirm-inline" role="group" aria-label="Подтверждение">
      <button
        type="button"
        className="btn danger"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          try {
            await onConfirm();
          } finally {
            setBusy(false);
            setAsking(false);
          }
        }}
      >
        {confirmLabel}
      </button>
      <button type="button" className="btn" onClick={() => setAsking(false)}>
        Нет
      </button>
    </span>
  );
}
