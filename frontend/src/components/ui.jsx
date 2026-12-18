import { useEffect, useId, useState } from 'react';
import { STATUS_LABELS } from '../utils/labels';

export function Loading({ label = 'Загрузка…' }) {
  return (
    <div className="state" role="status" aria-live="polite">
      <span className="spinner" aria-hidden="true" /> {label}
    </div>
  );
}

export function EmptyState({ title, children }) {
  return (
    <div className="state empty" role="status">
      <strong>{title}</strong>
      {children && <p>{children}</p>}
    </div>
  );
}

export function ErrorBox({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="alert error" role="alert">
      <span>{error.message || 'Что-то пошло не так'}</span>
      {onRetry && (
        <button type="button" className="btn small" onClick={onRetry}>
          Повторить
        </button>
      )}
    </div>
  );
}

export function StatusBadge({ status }) {
  return <span className={`badge status-${status}`}>{STATUS_LABELS[status] || status}</span>;
}

export function PageHeader({ title, subtitle, children }) {
  return (
    <header className="page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p className="muted">{subtitle}</p>}
      </div>
      {children && <div className="page-actions">{children}</div>}
    </header>
  );
}

export function Pagination({ page, totalPages, totalItems, onPage }) {
  if (!totalPages || totalPages <= 1) {
    return totalItems > 0 ? <p className="muted pagination-note">Всего: {totalItems}</p> : null;
  }
  return (
    <nav className="pagination" aria-label="Страницы">
      <button type="button" className="btn small" disabled={page <= 1} onClick={() => onPage(page - 1)}>
        ← Назад
      </button>
      <span aria-live="polite">
        Страница {page} из {totalPages} · всего {totalItems}
      </span>
      <button type="button" className="btn small" disabled={page >= totalPages} onClick={() => onPage(page + 1)}>
        Вперёд →
      </button>
    </nav>
  );
}

// ---------- form controls ----------

function FieldShell({ id, label, error, hint, children, className = '' }) {
  return (
    <div className={`field ${error ? 'has-error' : ''} ${className}`}>
      {label && <label htmlFor={id}>{label}</label>}
      {children}
      {hint && !error && <small className="muted">{hint}</small>}
      {error && (
        <small className="field-error" id={`${id}-error`}>
          {error}
        </small>
      )}
    </div>
  );
}

export function TextField({ label, error, hint, className, ...props }) {
  const id = useId();
  return (
    <FieldShell id={id} label={label} error={error} hint={hint} className={className}>
      <input id={id} aria-invalid={Boolean(error)} aria-describedby={error ? `${id}-error` : undefined} {...props} />
    </FieldShell>
  );
}

export function SelectField({ label, error, hint, className, children, ...props }) {
  const id = useId();
  return (
    <FieldShell id={id} label={label} error={error} hint={hint} className={className}>
      <select id={id} aria-invalid={Boolean(error)} {...props}>
        {children}
      </select>
    </FieldShell>
  );
}

export function TextAreaField({ label, error, hint, className, ...props }) {
  const id = useId();
  return (
    <FieldShell id={id} label={label} error={error} hint={hint} className={className}>
      <textarea id={id} rows={3} aria-invalid={Boolean(error)} {...props} />
    </FieldShell>
  );
}

export function CheckField({ label, ...props }) {
  const id = useId();
  return (
    <div className="field check">
      <input id={id} type="checkbox" {...props} />
      <label htmlFor={id}>{label}</label>
    </div>
  );
}

/** Search box that updates its parent only after the user stops typing. */
export function SearchInput({ value, onSearch, placeholder = 'Поиск', label = 'Поиск' }) {
  const [text, setText] = useState(value);
  useEffect(() => setText(value), [value]);
  useEffect(() => {
    if (text === value) return undefined;
    const t = setTimeout(() => onSearch(text.trim()), 350);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [text]);
  return (
    <div className="field search">
      <label htmlFor="search-input" className="sr-only">
        {label}
      </label>
      <input
        id="search-input"
        type="search"
        value={text}
        placeholder={placeholder}
        onChange={(e) => setText(e.target.value)}
      />
    </div>
  );
}

/** Shows a form-level server error (validation, conflict, ...). */
export function FormError({ error }) {
  if (!error) return null;
  return (
    <div className="alert error" role="alert">
      {error.message}
    </div>
  );
}
