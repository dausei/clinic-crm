import { useState } from 'react';
import { clientsApi } from '../api/clientsApi';
import { FormError, TextAreaField, TextField } from './ui';

/** Create (no `client`) or edit a client. Tags are typed as a comma-separated list. */
export default function ClientForm({ client, onSaved, onCancel }) {
  const [form, setForm] = useState({
    fullName: client?.fullName || '',
    phone: client?.phone || '',
    email: client?.email || '',
    birthDate: client?.birthDate || '',
    source: client?.source || '',
    tags: (client?.tags || []).join(', '),
    notes: client?.notes || '',
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [busy, setBusy] = useState(false);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setServerError(null);
    const next = {};
    if (!form.fullName.trim()) next.fullName = 'Укажите ФИО';
    if (!form.phone.trim()) next.phone = 'Укажите телефон';
    if (form.email && !/^\S+@\S+\.\S+$/.test(form.email)) next.email = 'Некорректный email';
    setErrors(next);
    if (Object.keys(next).length) return;

    const body = {
      fullName: form.fullName,
      phone: form.phone,
      email: form.email || null,
      birthDate: form.birthDate || null,
      source: form.source || null,
      notes: form.notes || null,
      tags: form.tags.split(',').map((t) => t.trim()).filter(Boolean),
    };
    setBusy(true);
    try {
      const saved = client ? await clientsApi.update(client.id, body) : await clientsApi.create(body);
      onSaved(saved);
    } catch (err) {
      setServerError(err);
      if (err.fieldErrors) setErrors(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="form" onSubmit={submit} noValidate>
      <TextField label="ФИО" value={form.fullName} onChange={set('fullName')} error={errors.fullName} autoFocus />
      <div className="grid-2">
        <TextField label="Телефон" type="tel" value={form.phone} placeholder="+7 701 123 45 67" onChange={set('phone')} error={errors.phone} />
        <TextField label="Email" type="email" value={form.email} onChange={set('email')} error={errors.email} />
      </div>
      <div className="grid-2">
        <TextField label="Дата рождения" type="date" value={form.birthDate} onChange={set('birthDate')} error={errors.birthDate} max={new Date().toISOString().slice(0, 10)} />
        <TextField label="Источник" value={form.source} onChange={set('source')} placeholder="instagram, рекомендация…" />
      </div>
      <TextField label="Метки" value={form.tags} onChange={set('tags')} hint="Через запятую: vip, аллергия" />
      <TextAreaField label="Заметки" value={form.notes} onChange={set('notes')} maxLength={4000} />
      <FormError error={serverError && !Object.keys(errors).length ? serverError : null} />
      <div className="row-actions end">
        <button type="button" className="btn" onClick={onCancel}>Отмена</button>
        <button type="submit" className="btn primary" disabled={busy}>{busy ? 'Сохраняем…' : 'Сохранить'}</button>
      </div>
    </form>
  );
}
