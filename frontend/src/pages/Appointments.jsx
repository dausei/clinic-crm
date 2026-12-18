import { useState } from 'react';
import { appointmentsApi } from '../api/appointmentsApi';
import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import AppointmentDetail from '../components/AppointmentDetail';
import AppointmentForm from '../components/AppointmentForm';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { EmptyState, ErrorBox, Loading, PageHeader, Pagination, SearchInput, SelectField, StatusBadge, TextField } from '../components/ui';
import { formatDate, splitLocal } from '../utils/format';
import { SOURCE_LABELS, STATUS_LABELS } from '../utils/labels';

const DEFAULTS = { q: '', status: '', doctorId: '', source: '', from: '', to: '', sort: 'startsAt', dir: 'desc', page: '1' };

export default function Appointments() {
  const { isManager, isDoctor } = useAuth();
  const toast = useToast();
  const [p, update] = useListParams(DEFAULTS);
  const [openId, setOpenId] = useState(null);
  const [creating, setCreating] = useState(false);

  const doctors = useAsync(() => (isDoctor ? Promise.resolve({ items: [] }) : clinicApi.staff({ role: 'DOCTOR', size: 100, sort: 'name' })), [isDoctor]);
  const list = useAsync(
    () =>
      appointmentsApi.list({
        q: p.q,
        status: p.status ? [p.status] : undefined,
        doctorId: p.doctorId,
        source: p.source,
        from: p.from,
        to: p.to,
        sort: `${p.sort},${p.dir}`,
        page: p.page,
        size: 15,
      }),
    [p.q, p.status, p.doctorId, p.source, p.from, p.to, p.sort, p.dir, p.page],
  );

  const quick = async (id, status) => {
    try {
      await appointmentsApi.setStatus(id, status);
      toast(status === 'CONFIRMED' ? 'Заявка подтверждена' : 'Заявка отклонена');
      list.reload();
    } catch (e) {
      toast(e.message, 'error');
    }
  };

  const hasFilters = ['q', 'status', 'doctorId', 'source', 'from', 'to'].some((k) => p[k]);

  return (
    <>
      <PageHeader title="Записи" subtitle={isDoctor ? 'Ваши приёмы' : 'Все записи клиники'}>
        {isManager && <button type="button" className="btn primary" onClick={() => setCreating(true)}>+ Новая запись</button>}
      </PageHeader>

      <div className="filters">
        <SearchInput value={p.q} onSearch={(q) => update({ q })} placeholder="Имя или телефон клиента" label="Поиск по клиенту" />
        <SelectField label="Статус" value={p.status} onChange={(e) => update({ status: e.target.value })}>
          <option value="">Все</option>
          {Object.entries(STATUS_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </SelectField>
        {!isDoctor && (
          <SelectField label="Врач" value={p.doctorId} onChange={(e) => update({ doctorId: e.target.value })}>
            <option value="">Все врачи</option>
            {(doctors.data?.items || []).map((d) => <option key={d.id} value={d.id}>{d.fullName}</option>)}
          </SelectField>
        )}
        <SelectField label="Источник" value={p.source} onChange={(e) => update({ source: e.target.value })}>
          <option value="">Любой</option>
          {Object.entries(SOURCE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </SelectField>
        <TextField label="С даты" type="date" value={p.from} onChange={(e) => update({ from: e.target.value })} />
        <TextField label="По дату" type="date" value={p.to} onChange={(e) => update({ to: e.target.value })} />
        <SelectField label="Сортировка" value={`${p.sort},${p.dir}`} onChange={(e) => { const [sort, dir] = e.target.value.split(','); update({ sort, dir }); }}>
          <option value="startsAt,desc">Сначала новые</option>
          <option value="startsAt,asc">Сначала ранние</option>
          <option value="createdAt,desc">Недавно созданные</option>
          <option value="status,asc">По статусу</option>
        </SelectField>
        {hasFilters && (
          <button type="button" className="btn small" onClick={() => update({ q: '', status: '', doctorId: '', source: '', from: '', to: '' })}>
            Сбросить
          </button>
        )}
      </div>

      {list.loading && !list.data && <Loading />}
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.data && list.data.items.length === 0 && (
        <EmptyState title={hasFilters ? 'Ничего не найдено' : 'Записей пока нет'}>
          {hasFilters ? 'Попробуйте изменить или сбросить фильтры.' : 'Создайте первую запись или дождитесь заявки с онлайн-записи.'}
        </EmptyState>
      )}
      {list.data && list.data.items.length > 0 && (
        <div className="table-wrap" aria-busy={list.loading}>
          <table>
            <thead>
              <tr><th>Дата и время</th><th>Клиент</th><th>Услуга</th><th>Врач</th><th>Статус</th><th><span className="sr-only">Действия</span></th></tr>
            </thead>
            <tbody>
              {list.data.items.map((a) => (
                <tr key={a.id}>
                  <td>{formatDate(splitLocal(a.startsAt).date)}<br /><span className="muted">{splitLocal(a.startsAt).time}–{splitLocal(a.endsAt).time}</span></td>
                  <td><button type="button" className="link-btn" onClick={() => setOpenId(a.id)}>{a.client.fullName}</button><br /><span className="muted">{a.client.phone}</span></td>
                  <td>{a.service.name}</td>
                  <td>{a.doctor.fullName}</td>
                  <td><StatusBadge status={a.status} />{a.source === 'ONLINE' && <small className="muted"> онлайн</small>}</td>
                  <td className="actions">
                    {isManager && a.status === 'REQUESTED' && (
                      <>
                        <button type="button" className="btn small primary" onClick={() => quick(a.id, 'CONFIRMED')}>Подтвердить</button>
                        <button type="button" className="btn small" onClick={() => quick(a.id, 'CANCELLED')}>Отклонить</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {list.data && <Pagination page={list.data.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={(page) => update({ page })} />}

      {openId && <AppointmentDetail id={openId} onClose={() => setOpenId(null)} onChanged={list.reload} />}
      {creating && (
        <Modal title="Новая запись" onClose={() => setCreating(false)} wide>
          <AppointmentForm onCancel={() => setCreating(false)} onSaved={() => { setCreating(false); toast('Запись создана'); list.reload(); }} />
        </Modal>
      )}
    </>
  );
}
