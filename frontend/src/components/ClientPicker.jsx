import { useEffect, useState } from 'react';
import { clientsApi } from '../api/clientsApi';
import { FormError, TextField } from './ui';

/** Pick an existing client by name/phone, or create one on the spot. */
export default function ClientPicker({ value, onChange, error }) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const [creating, setCreating] = useState(false);
  const [draft, setDraft] = useState({ fullName: '', phone: '' });
  const [createError, setCreateError] = useState(null);

  useEffect(() => {
    if (value || creating || query.trim().length < 2) {
      setResults([]);
      return undefined;
    }
    setSearching(true);
    let cancelled = false;
    const t = setTimeout(() => {
      clientsApi
        .list({ q: query.trim(), size: 6 })
        .then((page) => !cancelled && setResults(page.items))
        .catch(() => !cancelled && setResults([]))
        .finally(() => !cancelled && setSearching(false));
    }, 300);
    return () => {
      cancelled = true;
      clearTimeout(t);
    };
  }, [query, value, creating]);

  if (value) {
    return (
      <div className="field">
        <span className="label">Клиент</span>
        <div className="picked">
          <span>
            <strong>{value.fullName}</strong> <span className="muted">{value.phone}</span>
          </span>
          <button type="button" className="btn small" onClick={() => onChange(null)}>
            Изменить
          </button>
        </div>
      </div>
    );
  }

  if (creating) {
    const save = async () => {
      setCreateError(null);
      try {
        const created = await clientsApi.create({ fullName: draft.fullName, phone: draft.phone, source: 'администратор' });
        onChange(created);
        setCreating(false);
      } catch (e) {
        setCreateError(e);
      }
    };
    return (
      <fieldset className="subform">
        <legend>Новый клиент</legend>
        <TextField label="ФИО" value={draft.fullName} onChange={(e) => setDraft({ ...draft, fullName: e.target.value })} error={createError?.fieldErrors?.fullName} />
        <TextField label="Телефон" value={draft.phone} placeholder="+7 701 123 45 67" onChange={(e) => setDraft({ ...draft, phone: e.target.value })} error={createError?.fieldErrors?.phone} />
        <FormError error={createError && !createError.fieldErrors?.fullName && !createError.fieldErrors?.phone ? createError : null} />
        <div className="row-actions">
          <button type="button" className="btn primary small" onClick={save}>
            Создать клиента
          </button>
          <button type="button" className="btn small" onClick={() => setCreating(false)}>
            Отмена
          </button>
        </div>
      </fieldset>
    );
  }

  return (
    <div className="field">
      <label htmlFor="client-search">Клиент</label>
      <input
        id="client-search"
        type="search"
        value={query}
        autoComplete="off"
        placeholder="Начните вводить имя или телефон"
        onChange={(e) => setQuery(e.target.value)}
        aria-invalid={Boolean(error)}
      />
      {error && <small className="field-error">{error}</small>}
      {searching && <small className="muted">Поиск…</small>}
      {results.length > 0 && (
        <ul className="picker-results">
          {results.map((c) => (
            <li key={c.id}>
              <button type="button" onClick={() => onChange(c)}>
                <strong>{c.fullName}</strong> <span className="muted">{c.phone}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
      <button type="button" className="btn small link" onClick={() => setCreating(true)}>
        + Новый клиент
      </button>
    </div>
  );
}
