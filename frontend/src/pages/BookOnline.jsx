import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { publicApi } from '../api/publicApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import { EmptyState, ErrorBox, FormError, Loading, TextAreaField, TextField } from '../components/ui';
import { addDays, formatDateLong, formatDateTime, money, splitLocal, todayIn } from '../utils/format';

/** Guest page: no login. The chosen service/doctor/date live in the URL, so reload keeps the selection. */
export default function BookOnline() {
  const { slug } = useParams();
  const { isAuthenticated } = useAuth();
  const [sel, update] = useListParams({ service: '', doctor: '', date: '', time: '' });

  const clinic = useAsync(() => publicApi.clinic(slug), [slug]);
  const services = useAsync(() => publicApi.services(slug), [slug]);
  const doctors = useAsync(() => publicApi.doctors(slug), [slug]);

  const today = clinic.data ? todayIn(clinic.data.timezone) : '';
  const date = sel.date || today;

  const slots = useAsync(
    () => (sel.service && sel.doctor && date ? publicApi.slots(slug, { serviceId: sel.service, doctorId: sel.doctor, date }) : Promise.resolve([])),
    [slug, sel.service, sel.doctor, date],
  );

  const [contact, setContact] = useState({ fullName: '', phone: '', email: '', comment: '' });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(null);

  if (clinic.loading) return <Loading label="Загружаем страницу клиники…" />;
  if (clinic.error?.status === 404) {
    return (
      <PublicFrame>
        <EmptyState title="Клиника не найдена">Проверьте адрес страницы или уточните его у администратора клиники.</EmptyState>
        <p className="center"><Link to="/">На главную</Link></p>
      </PublicFrame>
    );
  }
  if (clinic.error) return <PublicFrame><ErrorBox error={clinic.error} onRetry={clinic.reload} /></PublicFrame>;

  const c = clinic.data;
  if (!c.onlineBookingEnabled) {
    return (
      <PublicFrame title={c.name}>
        <EmptyState title="Онлайн-запись временно недоступна">Позвоните в клинику, чтобы записаться на приём.</EmptyState>
      </PublicFrame>
    );
  }

  if (done) {
    return (
      <PublicFrame title={c.name}>
        <div className="panel success-panel" role="status">
          <h2>Заявка отправлена</h2>
          <p>
            {done.serviceName}, {done.doctorName}
            <br />
            <strong>{formatDateTime(done.startsAt)}</strong>
          </p>
          <p className="muted">Администратор клиники свяжется с вами по телефону и подтвердит запись. Номер заявки: {done.reference}.</p>
          <button type="button" className="btn" onClick={() => { setDone(null); update({ service: '', doctor: '', date: '', time: '' }); }}>
            Записаться ещё
          </button>
        </div>
      </PublicFrame>
    );
  }

  const service = services.data?.find((s) => String(s.id) === sel.service);
  const doctor = doctors.data?.find((d) => String(d.id) === sel.doctor);
  const grouped = (services.data || []).reduce((acc, s) => {
    const key = s.categoryName || 'Другое';
    (acc[key] = acc[key] || []).push(s);
    return acc;
  }, {});

  const submit = async (e) => {
    e.preventDefault();
    setServerError(null);
    const next = {};
    if (!contact.fullName.trim()) next.fullName = 'Укажите ваше имя';
    if (!/^[+\d][\d\s\-()]{9,}$/.test(contact.phone.trim())) next.phone = 'Введите номер телефона, например +7 701 123 45 67';
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      const res = await publicApi.book(slug, {
        fullName: contact.fullName,
        phone: contact.phone,
        email: contact.email || null,
        serviceId: Number(sel.service),
        doctorId: Number(sel.doctor),
        startsAt: `${date}T${sel.time}:00`,
        comment: contact.comment || null,
      });
      setDone(res);
    } catch (err) {
      setServerError(err);
      if (err.status === 409) slots.reload();
    } finally {
      setBusy(false);
    }
  };

  return (
    <PublicFrame title={c.name} authed={isAuthenticated}>
      <p className="muted center">
        Ежедневно {c.openTime.slice(0, 5)}–{c.closeTime.slice(0, 5)}
        {c.branches[0]?.address ? ` · ${c.branches[0].address}` : ''}
        {c.branches[0]?.phone ? ` · ${c.branches[0].phone}` : ''}
      </p>

      <section className="panel" aria-labelledby="step-service">
        <h2 id="step-service">1. Услуга</h2>
        {services.loading && <Loading />}
        <ErrorBox error={services.error} onRetry={services.reload} />
        {services.data?.length === 0 && <EmptyState title="Прайс-лист пока пуст" />}
        {Object.entries(grouped).map(([cat, list]) => (
          <fieldset key={cat} className="choice-group">
            <legend>{cat}</legend>
            {list.map((s) => (
              <label key={s.id} className={`choice ${sel.service === String(s.id) ? 'selected' : ''}`}>
                <input type="radio" name="service" checked={sel.service === String(s.id)} onChange={() => update({ service: s.id, time: '' })} />
                <span>
                  <strong>{s.name}</strong>
                  {s.description && <small className="muted">{s.description}</small>}
                </span>
                <span className="choice-meta">{s.durationMinutes} мин · {money(s.price, c.currency)}</span>
              </label>
            ))}
          </fieldset>
        ))}
      </section>

      {sel.service && (
        <section className="panel" aria-labelledby="step-doctor">
          <h2 id="step-doctor">2. Врач</h2>
          {doctors.loading && <Loading />}
          {doctors.data?.length === 0 && <EmptyState title="Нет врачей для онлайн-записи" />}
          <fieldset className="choice-group">
            <legend className="sr-only">Врач</legend>
            {(doctors.data || []).map((d) => (
              <label key={d.id} className={`choice ${sel.doctor === String(d.id) ? 'selected' : ''}`}>
                <input type="radio" name="doctor" checked={sel.doctor === String(d.id)} onChange={() => update({ doctor: d.id, time: '' })} />
                <span>
                  <strong>{d.fullName}</strong>
                  {d.specialty && <small className="muted">{d.specialty}</small>}
                </span>
              </label>
            ))}
          </fieldset>
        </section>
      )}

      {sel.service && sel.doctor && (
        <section className="panel" aria-labelledby="step-time">
          <h2 id="step-time">3. Дата и время</h2>
          <div className="date-nav">
            <button type="button" className="btn small" disabled={date <= today} onClick={() => update({ date: addDays(date, -1), time: '' })}>← Раньше</button>
            <input type="date" aria-label="Дата приёма" value={date} min={today} max={addDays(today, 90)} onChange={(e) => e.target.value && update({ date: e.target.value, time: '' })} />
            <button type="button" className="btn small" onClick={() => update({ date: addDays(date, 1), time: '' })}>Позже →</button>
          </div>
          <p className="muted">{formatDateLong(date)}</p>
          {slots.loading && <Loading label="Ищем свободное время…" />}
          <ErrorBox error={slots.error} onRetry={slots.reload} />
          {!slots.loading && slots.data?.length === 0 && <EmptyState title="На этот день свободного времени нет">Выберите другую дату или другого врача.</EmptyState>}
          <div className="chips" role="group" aria-label="Свободное время">
            {(slots.data || []).map((s) => {
              const t = splitLocal(s.startsAt).time;
              return (
                <button type="button" key={s.startsAt} className={`chip ${sel.time === t ? 'selected' : ''}`} aria-pressed={sel.time === t} onClick={() => update({ time: t })}>
                  {t}
                </button>
              );
            })}
          </div>
        </section>
      )}

      {sel.service && sel.doctor && sel.time && (
        <form className="panel form" onSubmit={submit} noValidate aria-labelledby="step-contact">
          <h2 id="step-contact">4. Ваши данные</h2>
          <p className="summary">
            {service?.name} · {doctor?.fullName} · <strong>{formatDateLong(date)}, {sel.time}</strong>
          </p>
          <TextField label="Имя" autoComplete="name" value={contact.fullName} onChange={(e) => setContact({ ...contact, fullName: e.target.value })} error={errors.fullName || serverError?.fieldErrors?.fullName} />
          <TextField label="Телефон" type="tel" autoComplete="tel" value={contact.phone} placeholder="+7 701 123 45 67" onChange={(e) => setContact({ ...contact, phone: e.target.value })} error={errors.phone || serverError?.fieldErrors?.phone} />
          <TextField label="Email (необязательно)" type="email" autoComplete="email" value={contact.email} onChange={(e) => setContact({ ...contact, email: e.target.value })} error={serverError?.fieldErrors?.email} />
          <TextAreaField label="Комментарий (необязательно)" value={contact.comment} onChange={(e) => setContact({ ...contact, comment: e.target.value })} maxLength={1000} />
          <FormError error={serverError && !serverError.fieldErrors?.fullName && !serverError.fieldErrors?.phone && !serverError.fieldErrors?.email ? serverError : null} />
          <button className="btn primary block" type="submit" disabled={busy}>{busy ? 'Отправляем…' : 'Отправить заявку'}</button>
          <small className="muted">Нажимая кнопку, вы соглашаетесь на обработку персональных данных для записи на приём.</small>
        </form>
      )}
    </PublicFrame>
  );
}

function PublicFrame({ title, children, authed }) {
  return (
    <div className="public-shell">
      <header className="public-header">
        <Link to="/" className="brand-inline"><span className="brand-mark" aria-hidden="true">+</span> Clinic CRM</Link>
        <nav aria-label="Аккаунт">
          {authed ? <Link className="btn" to="/app">В CRM</Link> : <Link className="btn" to="/login">Вход для сотрудников</Link>}
        </nav>
      </header>
      <main className="booking">
        {title && <h1 className="center">{title}</h1>}
        {children}
      </main>
    </div>
  );
}
