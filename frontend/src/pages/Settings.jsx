import { useState } from 'react';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useAuth } from '../auth/AuthContext';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { CheckField, EmptyState, ErrorBox, FormError, Loading, PageHeader, SelectField, TextField } from '../components/ui';
import { TIMEZONES } from '../utils/labels';

export default function Settings() {
  const { clinic, reload } = useAuth();
  const toast = useToast();
  const [form, setForm] = useState({
    name: clinic.name,
    timezone: clinic.timezone,
    currency: clinic.currency,
    openTime: clinic.openTime.slice(0, 5),
    closeTime: clinic.closeTime.slice(0, 5),
    slotMinutes: clinic.slotMinutes,
    onlineBookingEnabled: clinic.onlineBookingEnabled,
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [editingBranch, setEditingBranch] = useState(null);
  const branches = useAsync(() => clinicApi.branches(), []);

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  const publicUrl = `${window.location.origin}/c/${clinic.slug}`;

  const save = async (e) => {
    e.preventDefault();
    setServerError(null);
    const next = {};
    if (!form.name.trim()) next.name = 'Укажите название';
    if (form.openTime >= form.closeTime) next.closeTime = 'Закрытие должно быть позже открытия';
    if (!/^[A-Za-z]{3}$/.test(form.currency)) next.currency = 'Три латинские буквы, например KZT';
    const slot = Number(form.slotMinutes);
    if (!Number.isInteger(slot) || slot < 5 || slot > 240) next.slotMinutes = 'От 5 до 240 минут';
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      await clinicApi.update({
        ...form,
        currency: form.currency.toUpperCase(),
        openTime: `${form.openTime}:00`,
        closeTime: `${form.closeTime}:00`,
        slotMinutes: slot,
      });
      await reload();
      toast('Настройки сохранены');
    } catch (err) {
      setServerError(err);
      if (err.fieldErrors) setErrors(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader title="Настройки клиники" subtitle="Параметры хранятся в базе и применяются сразу" />

      <form className="panel form narrow" onSubmit={save} noValidate>
        <h2>Основное</h2>
        <TextField label="Название клиники" value={form.name} onChange={set('name')} error={errors.name} />
        <div className="grid-2">
          <SelectField label="Часовой пояс" value={form.timezone} onChange={set('timezone')}>
            {[...new Set([form.timezone, ...TIMEZONES])].map((z) => <option key={z} value={z}>{z}</option>)}
          </SelectField>
          <TextField label="Валюта" value={form.currency} onChange={set('currency')} maxLength={3} error={errors.currency} />
        </div>
        <div className="grid-3">
          <TextField label="Открытие" type="time" value={form.openTime} onChange={set('openTime')} />
          <TextField label="Закрытие" type="time" value={form.closeTime} onChange={set('closeTime')} error={errors.closeTime} />
          <TextField label="Шаг записи, мин" type="number" min="5" max="240" step="5" value={form.slotMinutes} onChange={set('slotMinutes')} error={errors.slotMinutes} />
        </div>
        <CheckField label="Онлайн-запись для пациентов включена" checked={form.onlineBookingEnabled} onChange={(e) => setForm({ ...form, onlineBookingEnabled: e.target.checked })} />
        <p className="muted">
          Страница онлайн-записи: <a href={publicUrl} target="_blank" rel="noreferrer">{publicUrl}</a>
        </p>
        <FormError error={serverError && !Object.keys(errors).length ? serverError : null} />
        <div className="row-actions end">
          <button className="btn primary" type="submit" disabled={busy}>{busy ? 'Сохраняем…' : 'Сохранить'}</button>
        </div>
      </form>

      <section className="panel narrow" aria-labelledby="branches">
        <div className="panel-head">
          <h2 id="branches">Филиалы</h2>
          <button type="button" className="btn small primary" onClick={() => setEditingBranch({})}>+ Филиал</button>
        </div>
        {branches.loading && !branches.data && <Loading />}
        <ErrorBox error={branches.error} onRetry={branches.reload} />
        {branches.data?.length === 0 && <EmptyState title="Филиалов нет" />}
        <ul className="list plain">
          {(branches.data || []).map((b) => (
            <li key={b.id} className={`cat-row ${b.active ? '' : 'inactive'}`}>
              <span className="grow">
                <strong>{b.name}</strong>{!b.active && ' (отключён)'}
                <br /><small className="muted">{[b.address, b.phone].filter(Boolean).join(' · ') || 'Адрес не указан'}</small>
              </span>
              <button type="button" className="btn small" onClick={() => setEditingBranch(b)}>Изменить</button>
            </li>
          ))}
        </ul>
      </section>

      {editingBranch && (
        <Modal title={editingBranch.id ? 'Изменить филиал' : 'Новый филиал'} onClose={() => setEditingBranch(null)}>
          <BranchForm branch={editingBranch.id ? editingBranch : null} onCancel={() => setEditingBranch(null)} onSaved={() => { setEditingBranch(null); toast('Филиал сохранён'); branches.reload(); }} />
        </Modal>
      )}
    </>
  );
}

function BranchForm({ branch, onSaved, onCancel }) {
  const [form, setForm] = useState({ name: branch?.name || '', address: branch?.address || '', phone: branch?.phone || '', active: branch?.active ?? true });
  const [error, setError] = useState(null);
  const [nameError, setNameError] = useState('');
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    if (!form.name.trim()) return setNameError('Укажите название');
    setNameError('');
    try {
      const body = { name: form.name, address: form.address || null, phone: form.phone || null, active: form.active };
      if (branch) await clinicApi.updateBranch(branch.id, body);
      else await clinicApi.createBranch(body);
      return onSaved();
    } catch (err) {
      return setError(err);
    }
  };

  return (
    <form className="form" onSubmit={submit} noValidate>
      <TextField label="Название" value={form.name} onChange={set('name')} error={nameError} autoFocus />
      <TextField label="Адрес" value={form.address} onChange={set('address')} />
      <TextField label="Телефон" type="tel" value={form.phone} onChange={set('phone')} />
      {branch && <CheckField label="Филиал работает" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />}
      <FormError error={error} />
      <div className="row-actions end">
        <button type="button" className="btn" onClick={onCancel}>Отмена</button>
        <button type="submit" className="btn primary">Сохранить</button>
      </div>
    </form>
  );
}
