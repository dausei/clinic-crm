import { useState } from 'react';
import { appointmentsApi } from '../api/appointmentsApi';
import { catalogApi } from '../api/catalogApi';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useAuth } from '../auth/AuthContext';
import ClientPicker from './ClientPicker';
import { ErrorBox, FormError, Loading, SelectField, TextAreaField, TextField } from './ui';
import { money, splitLocal, todayIn } from '../utils/format';

/**
 * Create or reschedule an appointment.
 * initial: { id?, client?, doctorId?, serviceId?, branchId?, date?, time?, comment? }
 */
export default function AppointmentForm({ initial = {}, onSaved, onCancel }) {
  const { clinic } = useAuth();
  const editing = Boolean(initial.id);

  const lists = useAsync(
    () =>
      Promise.all([
        clinicApi.staff({ role: 'DOCTOR', active: true, size: 100, sort: 'name' }),
        catalogApi.services({ active: true, size: 100, sort: 'name' }),
        clinicApi.branches({ activeOnly: true }),
      ]),
    [],
  );

  const [form, setForm] = useState({
    client: initial.client || null,
    doctorId: initial.doctorId || '',
    serviceId: initial.serviceId || '',
    branchId: initial.branchId || '',
    date: initial.date || todayIn(clinic.timezone),
    time: initial.time || '',
    comment: initial.comment || '',
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [saving, setSaving] = useState(false);

  const set = (patch) => setForm((f) => ({ ...f, ...patch }));

  const ready = form.doctorId && form.serviceId && form.date;
  const slots = useAsync(
    () => (ready ? appointmentsApi.availability({ doctorId: form.doctorId, serviceId: form.serviceId, date: form.date }) : Promise.resolve([])),
    [form.doctorId, form.serviceId, form.date],
  );

  if (lists.loading) return <Loading />;
  if (lists.error) return <ErrorBox error={lists.error} onRetry={lists.reload} />;
  const [doctors, services, branches] = [lists.data[0].items, lists.data[1].items, lists.data[2]];

  const validate = () => {
    const e = {};
    if (!form.client) e.client = 'Выберите или создайте клиента';
    if (!form.doctorId) e.doctorId = 'Выберите врача';
    if (!form.serviceId) e.serviceId = 'Выберите услугу';
    if (!form.date) e.date = 'Укажите дату';
    if (!form.time) e.time = 'Укажите время';
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const submit = async (ev) => {
    ev.preventDefault();
    setServerError(null);
    if (!validate()) return;
    setSaving(true);
    const body = {
      clientId: form.client.id,
      doctorId: Number(form.doctorId),
      serviceId: Number(form.serviceId),
      branchId: form.branchId ? Number(form.branchId) : null,
      startsAt: `${form.date}T${form.time}:00`,
      comment: form.comment || null,
    };
    try {
      const saved = editing ? await appointmentsApi.update(initial.id, body) : await appointmentsApi.create(body);
      onSaved(saved);
    } catch (e) {
      setServerError(e);
    } finally {
      setSaving(false);
    }
  };

  const selectedService = services.find((s) => String(s.id) === String(form.serviceId));

  return (
    <form onSubmit={submit} noValidate className="form">
      <ClientPicker value={form.client} onChange={(client) => set({ client })} error={errors.client} />

      <div className="grid-2">
        <SelectField label="Услуга" value={form.serviceId} onChange={(e) => set({ serviceId: e.target.value, time: '' })} error={errors.serviceId}>
          <option value="">— выберите —</option>
          {services.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name} · {s.durationMinutes} мин · {money(s.price, clinic.currency)}
            </option>
          ))}
        </SelectField>
        <SelectField label="Врач" value={form.doctorId} onChange={(e) => set({ doctorId: e.target.value, time: '' })} error={errors.doctorId}>
          <option value="">— выберите —</option>
          {doctors.map((d) => (
            <option key={d.id} value={d.id}>
              {d.fullName}
              {d.specialty ? ` · ${d.specialty}` : ''}
            </option>
          ))}
        </SelectField>
      </div>

      {branches.length > 1 && (
        <SelectField label="Филиал" value={form.branchId} onChange={(e) => set({ branchId: e.target.value })}>
          <option value="">Основной</option>
          {branches.map((b) => (
            <option key={b.id} value={b.id}>
              {b.name}
            </option>
          ))}
        </SelectField>
      )}

      <div className="grid-2">
        <TextField label="Дата" type="date" value={form.date} onChange={(e) => set({ date: e.target.value, time: '' })} error={errors.date} />
        <TextField label="Время начала" type="time" step={clinic.slotMinutes * 60} value={form.time} onChange={(e) => set({ time: e.target.value })} error={errors.time} />
      </div>

      {ready && (
        <div className="slots" aria-live="polite">
          <span className="label">Свободное время{selectedService ? ` (${selectedService.durationMinutes} мин)` : ''}</span>
          {slots.loading ? (
            <small className="muted">Проверяем расписание…</small>
          ) : slots.data?.length ? (
            <div className="chips">
              {slots.data.map((s) => {
                const t = splitLocal(s.startsAt).time;
                return (
                  <button type="button" key={s.startsAt} className={`chip ${form.time === t ? 'selected' : ''}`} aria-pressed={form.time === t} onClick={() => set({ time: t })}>
                    {t}
                  </button>
                );
              })}
            </div>
          ) : (
            <small className="muted">В этот день у врача нет свободного времени. Можно ввести время вручную.</small>
          )}
        </div>
      )}

      <TextAreaField label="Комментарий" value={form.comment} onChange={(e) => set({ comment: e.target.value })} maxLength={2000} />
      <FormError error={serverError} />

      <div className="row-actions end">
        <button type="button" className="btn" onClick={onCancel}>
          Отмена
        </button>
        <button type="submit" className="btn primary" disabled={saving}>
          {saving ? 'Сохраняем…' : editing ? 'Сохранить' : 'Записать'}
        </button>
      </div>
    </form>
  );
}
