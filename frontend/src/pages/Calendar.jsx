import { useMemo, useState } from 'react';
import { appointmentsApi } from '../api/appointmentsApi';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import AppointmentDetail from '../components/AppointmentDetail';
import AppointmentForm from '../components/AppointmentForm';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { EmptyState, ErrorBox, Loading, PageHeader } from '../components/ui';
import { addDays, formatDateLong, hhmmFromMinutes, minutesOfDay, splitLocal, todayIn } from '../utils/format';

const PX_PER_MIN = 1.3;
const VISIBLE = 'REQUESTED,CONFIRMED,ARRIVED,COMPLETED';

/** Day view: one column per doctor, appointments as blocks positioned by time. */
export default function Calendar() {
  const { clinic, isManager } = useAuth();
  const toast = useToast();
  const today = todayIn(clinic.timezone);
  const [params, update] = useListParams({ date: today });
  const date = params.date;

  const [openId, setOpenId] = useState(null);
  const [creating, setCreating] = useState(null);

  const doctors = useAsync(() => clinicApi.staff({ role: 'DOCTOR', active: true, size: 100, sort: 'name' }), []);
  const day = useAsync(() => appointmentsApi.list({ from: date, to: date, status: VISIBLE.split(','), size: 100, sort: 'startsAt' }), [date]);

  const open = minutesOfDay(clinic.openTime.slice(0, 5));
  const close = minutesOfDay(clinic.closeTime.slice(0, 5));
  const items = day.data?.items || [];

  // widen the grid if somebody is booked outside the opening hours
  const [from, to] = useMemo(() => {
    let lo = open;
    let hi = close;
    items.forEach((a) => {
      lo = Math.min(lo, minutesOfDay(splitLocal(a.startsAt).time));
      hi = Math.max(hi, minutesOfDay(splitLocal(a.endsAt).time));
    });
    return [Math.floor(lo / 60) * 60, Math.ceil(hi / 60) * 60];
  }, [items, open, close]);

  const columns = doctors.data?.items || [];
  const height = (to - from) * PX_PER_MIN;
  const hours = [];
  for (let m = from; m < to; m += 60) hours.push(m);

  const onColumnClick = (doctorId, e) => {
    if (!isManager || e.target !== e.currentTarget) return;
    const rect = e.currentTarget.getBoundingClientRect();
    const raw = (e.clientY - rect.top) / PX_PER_MIN + from;
    const step = clinic.slotMinutes;
    const snapped = Math.floor(raw / step) * step;
    setCreating({ doctorId, date, time: hhmmFromMinutes(snapped) });
  };

  const refresh = () => day.reload();

  return (
    <>
      <PageHeader title="Расписание" subtitle={formatDateLong(date)}>
        <div className="date-nav">
          <button type="button" className="btn small" aria-label="Предыдущий день" onClick={() => update({ date: addDays(date, -1) })}>←</button>
          <input type="date" aria-label="Дата" value={date} onChange={(e) => e.target.value && update({ date: e.target.value })} />
          <button type="button" className="btn small" aria-label="Следующий день" onClick={() => update({ date: addDays(date, 1) })}>→</button>
          <button type="button" className="btn small" disabled={date === today} onClick={() => update({ date: today })}>Сегодня</button>
        </div>
        {isManager && (
          <button type="button" className="btn primary" onClick={() => setCreating({ date })}>+ Новая запись</button>
        )}
      </PageHeader>

      {(doctors.loading || day.loading) && !day.data && <Loading />}
      <ErrorBox error={doctors.error || day.error} onRetry={() => { doctors.reload(); day.reload(); }} />
      {doctors.data && columns.length === 0 && (
        <EmptyState title="В клинике нет врачей">Добавьте врача в разделе «Сотрудники», и расписание появится здесь.</EmptyState>
      )}

      {columns.length > 0 && (
        <div className="calendar" style={{ '--cols': columns.length }}>
          <div className="cal-head">
            <div className="cal-corner" />
            {columns.map((d) => (
              <div key={d.id} className="cal-doctor">
                <strong>{d.fullName}</strong>
                {d.specialty && <small className="muted">{d.specialty}</small>}
              </div>
            ))}
          </div>
          <div className="cal-body" style={{ height }}>
            <div className="cal-hours" aria-hidden="true">
              {hours.map((m) => (
                <div key={m} className="cal-hour" style={{ top: (m - from) * PX_PER_MIN }}>{hhmmFromMinutes(m)}</div>
              ))}
            </div>
            {columns.map((d) => (
              <div
                key={d.id}
                className={`cal-col ${isManager ? 'clickable' : ''}`}
                onClick={(e) => onColumnClick(d.id, e)}
                role="list"
                aria-label={`Записи: ${d.fullName}`}
              >
                {hours.map((m) => <div key={m} className="cal-line" style={{ top: (m - from) * PX_PER_MIN }} aria-hidden="true" />)}
                {items.filter((a) => a.doctor.id === d.id).map((a) => {
                  const start = minutesOfDay(splitLocal(a.startsAt).time);
                  const end = minutesOfDay(splitLocal(a.endsAt).time);
                  return (
                    <button
                      type="button"
                      role="listitem"
                      key={a.id}
                      className={`cal-appt status-${a.status}`}
                      style={{ top: (start - from) * PX_PER_MIN, height: Math.max((end - start) * PX_PER_MIN - 2, 22) }}
                      onClick={() => setOpenId(a.id)}
                    >
                      <strong>{splitLocal(a.startsAt).time} {a.client.fullName}</strong>
                      <span>{a.service.name}</span>
                    </button>
                  );
                })}
              </div>
            ))}
          </div>
        </div>
      )}

      {openId && <AppointmentDetail id={openId} onClose={() => setOpenId(null)} onChanged={refresh} />}
      {creating && (
        <Modal title="Новая запись" onClose={() => setCreating(null)} wide>
          <AppointmentForm
            initial={creating}
            onCancel={() => setCreating(null)}
            onSaved={() => { setCreating(null); toast('Запись создана'); refresh(); }}
          />
        </Modal>
      )}
    </>
  );
}
