import { useState } from 'react';
import { Link } from 'react-router-dom';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useAuth } from '../auth/AuthContext';
import AppointmentDetail from '../components/AppointmentDetail';
import { ErrorBox, EmptyState, Loading, PageHeader, StatusBadge } from '../components/ui';
import { formatDateLong, splitLocal, todayIn } from '../utils/format';
import { STATUS_LABELS } from '../utils/labels';

export default function Dashboard() {
  const { user, clinic, isDoctor } = useAuth();
  const { data, error, loading, reload } = useAsync(() => clinicApi.dashboard(), []);
  const [openId, setOpenId] = useState(null);

  return (
    <>
      <PageHeader title={`Здравствуйте, ${user.fullName.split(' ')[0]}`} subtitle={formatDateLong(todayIn(clinic.timezone))}>
        <Link className="btn primary" to="/app/calendar">Открыть расписание</Link>
      </PageHeader>
      {loading && <Loading />}
      <ErrorBox error={error} onRetry={reload} />
      {data && (
        <>
          {data.pendingRequests > 0 && (
            <div className="alert info" role="status">
              <span>
                {isDoctor ? 'Ожидают подтверждения' : 'Новые заявки с онлайн-записи'}: <strong>{data.pendingRequests}</strong>
              </span>
              <Link className="btn small" to="/app/appointments?status=REQUESTED&sort=startsAt">Разобрать</Link>
            </div>
          )}

          <div className="stat-grid">
            <Stat label="Записей на сегодня" value={data.todayTotal} />
            <Stat label="Заявок ждут ответа" value={data.pendingRequests} />
            <Stat label="Клиентов в базе" value={data.totalClients} />
            <Stat label="Новых за месяц" value={data.newClientsThisMonth} />
          </div>

          <div className="two-col">
            <section className="panel" aria-labelledby="next">
              <h2 id="next">Ближайшие записи сегодня</h2>
              {data.nextAppointments.length === 0 ? (
                <EmptyState title="На сегодня больше нет записей" />
              ) : (
                <ul className="list">
                  {data.nextAppointments.map((a) => (
                    <li key={a.id}>
                      <button type="button" className="list-row" onClick={() => setOpenId(a.id)}>
                        <span className="time">{splitLocal(a.startsAt).time}</span>
                        <span className="grow">
                          <strong>{a.client.fullName}</strong>
                          <small className="muted">{a.service.name} · {a.doctor.fullName}</small>
                        </span>
                        <StatusBadge status={a.status} />
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="panel" aria-labelledby="by-status">
              <h2 id="by-status">Сегодня по статусам</h2>
              <ul className="kv">
                {Object.entries(data.todayByStatus).map(([status, count]) => (
                  <li key={status}>
                    <span>{STATUS_LABELS[status]}</span>
                    <strong>{count}</strong>
                  </li>
                ))}
              </ul>
            </section>
          </div>
        </>
      )}
      {openId && <AppointmentDetail id={openId} onClose={() => setOpenId(null)} onChanged={reload} />}
    </>
  );
}

function Stat({ label, value }) {
  return (
    <div className="stat">
      <span className="stat-value">{value}</span>
      <span className="muted">{label}</span>
    </div>
  );
}
