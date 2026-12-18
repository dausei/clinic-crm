import { useState } from 'react';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import ConfirmButton from '../components/ConfirmButton';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { CheckField, EmptyState, ErrorBox, FormError, Loading, PageHeader, Pagination, SearchInput, SelectField, TextField } from '../components/ui';
import { ROLE_LABELS } from '../utils/labels';

const DEFAULTS = { q: '', role: '', active: '', sort: 'name', page: '1' };

export default function Staff() {
  const { user, isOwner } = useAuth();
  const toast = useToast();
  const [p, update] = useListParams(DEFAULTS);
  const [editing, setEditing] = useState(null);

  const list = useAsync(
    () => clinicApi.staff({ q: p.q, role: p.role, active: p.active, sort: p.sort, page: p.page, size: 15 }),
    [p.q, p.role, p.active, p.sort, p.page],
  );
  const hasFilters = p.q || p.role || p.active;

  const deactivate = async (s) => {
    try {
      await clinicApi.deactivateStaff(s.id);
      toast('Сотрудник отключён');
      list.reload();
    } catch (e) {
      toast(e.message, 'error');
    }
  };

  return (
    <>
      <PageHeader title="Сотрудники" subtitle={isOwner ? 'Добавляйте администраторов и врачей и управляйте доступом' : 'Только просмотр. Изменять сотрудников может владелец.'}>
        {isOwner && <button type="button" className="btn primary" onClick={() => setEditing({})}>+ Новый сотрудник</button>}
      </PageHeader>

      <div className="filters">
        <SearchInput value={p.q} onSearch={(q) => update({ q })} placeholder="Имя, email или специальность" label="Поиск сотрудника" />
        <SelectField label="Роль" value={p.role} onChange={(e) => update({ role: e.target.value })}>
          <option value="">Все</option>
          {Object.entries(ROLE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </SelectField>
        <SelectField label="Доступ" value={p.active} onChange={(e) => update({ active: e.target.value })}>
          <option value="">Все</option>
          <option value="true">Активные</option>
          <option value="false">Отключённые</option>
        </SelectField>
        <SelectField label="Сортировка" value={p.sort} onChange={(e) => update({ sort: e.target.value })}>
          <option value="name">По имени</option>
          <option value="role">По роли</option>
          <option value="createdAt">По дате добавления</option>
        </SelectField>
        {hasFilters && <button type="button" className="btn small" onClick={() => update({ q: '', role: '', active: '' })}>Сбросить</button>}
      </div>

      {list.loading && !list.data && <Loading />}
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.data?.items.length === 0 && <EmptyState title="Сотрудники не найдены">Измените или сбросьте фильтры.</EmptyState>}
      {list.data?.items.length > 0 && (
        <div className="table-wrap" aria-busy={list.loading}>
          <table>
            <thead><tr><th>Сотрудник</th><th>Роль</th><th>Телефон</th><th>Доступ</th>{isOwner && <th><span className="sr-only">Действия</span></th>}</tr></thead>
            <tbody>
              {list.data.items.map((s) => (
                <tr key={s.id} className={s.active ? '' : 'inactive'}>
                  <td><strong>{s.fullName}</strong>{s.id === user.id && <small className="muted"> (вы)</small>}<br /><small className="muted">{s.email}{s.specialty ? ` · ${s.specialty}` : ''}</small></td>
                  <td>{ROLE_LABELS[s.role]}</td>
                  <td>{s.phone || '—'}</td>
                  <td>{s.active ? 'Активен' : 'Отключён'}</td>
                  {isOwner && (
                    <td className="actions">
                      <button type="button" className="btn small" onClick={() => setEditing(s)}>Изменить</button>
                      {s.active && s.role !== 'OWNER' && <ConfirmButton className="btn small danger" confirmLabel="Да, отключить" onConfirm={() => deactivate(s)}>Отключить</ConfirmButton>}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {list.data && <Pagination page={list.data.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={(page) => update({ page })} />}

      {editing && (
        <Modal title={editing.id ? 'Изменить сотрудника' : 'Новый сотрудник'} onClose={() => setEditing(null)}>
          <StaffForm staff={editing.id ? editing : null} onCancel={() => setEditing(null)} onSaved={() => { setEditing(null); toast('Сотрудник сохранён'); list.reload(); }} />
        </Modal>
      )}
    </>
  );
}

function StaffForm({ staff, onSaved, onCancel }) {
  const isOwnerRecord = staff?.role === 'OWNER';
  const [form, setForm] = useState({
    fullName: staff?.fullName || '',
    email: staff?.email || '',
    phone: staff?.phone || '',
    role: staff?.role || 'DOCTOR',
    specialty: staff?.specialty || '',
    active: staff?.active ?? true,
    password: '',
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setServerError(null);
    const next = {};
    if (!form.fullName.trim()) next.fullName = 'Укажите имя';
    if (!staff && !/^\S+@\S+\.\S+$/.test(form.email)) next.email = 'Введите корректный email';
    if ((!staff || form.password) && (form.password.length < 8 || !/\d/.test(form.password) || !/[A-Za-zА-Яа-я]/.test(form.password))) {
      next.password = 'Минимум 8 символов, буквы и цифры';
    }
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      if (staff) {
        await clinicApi.updateStaff(staff.id, {
          fullName: form.fullName, phone: form.phone || null, role: form.role, specialty: form.specialty || null,
          active: form.active, password: form.password || null,
        });
      } else {
        await clinicApi.createStaff({
          email: form.email, password: form.password, fullName: form.fullName, phone: form.phone || null,
          role: form.role, specialty: form.specialty || null,
        });
      }
      onSaved();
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
      <TextField label="Email (логин)" type="email" value={form.email} onChange={set('email')} error={errors.email} disabled={Boolean(staff)} />
      <div className="grid-2">
        <TextField label="Телефон" type="tel" value={form.phone} onChange={set('phone')} />
        <SelectField label="Роль" value={form.role} onChange={set('role')} disabled={isOwnerRecord}>
          {isOwnerRecord ? <option value="OWNER">{ROLE_LABELS.OWNER}</option> : (
            <>
              <option value="DOCTOR">{ROLE_LABELS.DOCTOR}</option>
              <option value="ADMIN">{ROLE_LABELS.ADMIN}</option>
            </>
          )}
        </SelectField>
      </div>
      {form.role === 'DOCTOR' && <TextField label="Специальность" value={form.specialty} onChange={set('specialty')} placeholder="Косметолог, дерматолог…" />}
      <TextField
        label={staff ? 'Новый пароль (оставьте пустым, чтобы не менять)' : 'Пароль'}
        type="password"
        autoComplete="new-password"
        value={form.password}
        onChange={set('password')}
        error={errors.password}
        hint="Сообщите пароль сотруднику лично; он сможет сменить его в профиле"
      />
      {staff && !isOwnerRecord && <CheckField label="Доступ разрешён" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />}
      <FormError error={serverError && !Object.keys(errors).length ? serverError : null} />
      <div className="row-actions end">
        <button type="button" className="btn" onClick={onCancel}>Отмена</button>
        <button type="submit" className="btn primary" disabled={busy}>{busy ? 'Сохраняем…' : 'Сохранить'}</button>
      </div>
    </form>
  );
}
