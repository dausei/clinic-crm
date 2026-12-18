import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { clientsApi } from '../api/clientsApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import AppointmentDetail from '../components/AppointmentDetail';
import AppointmentForm from '../components/AppointmentForm';
import ClientForm from '../components/ClientForm';
import ConfirmButton from '../components/ConfirmButton';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { EmptyState, ErrorBox, FormError, Loading, PageHeader, Pagination, StatusBadge } from '../components/ui';
import { formatDate, formatDateTime, money, splitLocal } from '../utils/format';

export default function ClientDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const { clinic, isManager } = useAuth();
  const [p, update] = useListParams({ page: '1' });
  const [editing, setEditing] = useState(false);
  const [booking, setBooking] = useState(false);
  const [openId, setOpenId] = useState(null);
  const [deleteError, setDeleteError] = useState(null);

  const card = useAsync(() => clientsApi.get(id), [id]);
  const history = useAsync(() => clientsApi.history(id, { page: p.page, size: 10 }), [id, p.page]);

  if (card.loading && !card.data) return <Loading />;
  if (card.error) {
    return card.error.status === 404 ? (
      <EmptyState title="Клиент не найден"><Link to="/app/clients">Вернуться к списку</Link></EmptyState>
    ) : (
      <ErrorBox error={card.error} onRetry={card.reload} />
    );
  }

  const { client, stats } = card.data;
  const refreshAll = () => { card.reload(); history.reload(); };

  const remove = async () => {
    setDeleteError(null);
    try {
      await clientsApi.remove(client.id);
      toast('Клиент удалён');
      navigate('/app/clients', { replace: true });
    } catch (e) {
      setDeleteError(e);
    }
  };

  return (
    <>
      <PageHeader title={client.fullName} subtitle={<Link to="/app/clients">← Все клиенты</Link>}>
        {isManager && (
          <>
            <button type="button" className="btn primary" onClick={() => setBooking(true)}>Записать на приём</button>
            <button type="button" className="btn" onClick={() => setEditing(true)}>Редактировать</button>
          </>
        )}
      </PageHeader>

      <div className="two-col">
        <section className="panel" aria-labelledby="contacts">
          <h2 id="contacts">Контакты</h2>
          <dl className="facts">
            <dt>Телефон</dt><dd><a href={`tel:${client.phone}`}>{client.phone}</a></dd>
            <dt>Email</dt><dd>{client.email ? <a href={`mailto:${client.email}`}>{client.email}</a> : '—'}</dd>
            <dt>Дата рождения</dt><dd>{client.birthDate ? formatDate(client.birthDate) : '—'}</dd>
            <dt>Источник</dt><dd>{client.source || '—'}</dd>
            <dt>Метки</dt><dd>{client.tags.length ? client.tags.map((t) => <span key={t} className="tag">{t}</span>) : '—'}</dd>
            <dt>Заметки</dt><dd className="pre">{client.notes || '—'}</dd>
          </dl>
        </section>

        <section className="panel" aria-labelledby="stats">
          <h2 id="stats">Визиты</h2>
          <ul className="kv">
            <li><span>Всего записей</span><strong>{stats.visitsCount}</strong></li>
            <li><span>Последний визит</span><strong>{stats.lastVisitAt ? formatDateTime(stats.lastVisitAt) : '—'}</strong></li>
            <li><span>Ближайшая запись</span><strong>{stats.nextVisitAt ? formatDateTime(stats.nextVisitAt) : '—'}</strong></li>
          </ul>
        </section>
      </div>

      <section className="panel" aria-labelledby="history">
        <h2 id="history">История записей</h2>
        {history.loading && !history.data && <Loading />}
        <ErrorBox error={history.error} onRetry={history.reload} />
        {history.data?.items.length === 0 && <EmptyState title="Записей пока не было" />}
        {history.data?.items.length > 0 && (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Когда</th><th>Услуга</th><th>Врач</th><th>Стоимость</th><th>Статус</th></tr></thead>
              <tbody>
                {history.data.items.map((a) => (
                  <tr key={a.id}>
                    <td><button type="button" className="link-btn" onClick={() => setOpenId(a.id)}>{formatDate(splitLocal(a.startsAt).date)}, {splitLocal(a.startsAt).time}</button></td>
                    <td>{a.service.name}</td>
                    <td>{a.doctor.fullName}</td>
                    <td>{money(a.price, clinic.currency)}</td>
                    <td><StatusBadge status={a.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {history.data && <Pagination page={history.data.page} totalPages={history.data.totalPages} totalItems={history.data.totalItems} onPage={(page) => update({ page })} />}
      </section>

      {isManager && (
        <section className="danger-zone">
          <FormError error={deleteError} />
          <ConfirmButton onConfirm={remove}>Удалить клиента</ConfirmButton>
          <small className="muted"> Удалить можно только клиента без записей.</small>
        </section>
      )}

      {editing && (
        <Modal title="Редактировать клиента" onClose={() => setEditing(false)}>
          <ClientForm client={client} onCancel={() => setEditing(false)} onSaved={() => { setEditing(false); toast('Изменения сохранены'); card.reload(); }} />
        </Modal>
      )}
      {booking && (
        <Modal title="Новая запись" onClose={() => setBooking(false)} wide>
          <AppointmentForm
            initial={{ client: { id: client.id, fullName: client.fullName, phone: client.phone } }}
            onCancel={() => setBooking(false)}
            onSaved={() => { setBooking(false); toast('Запись создана'); refreshAll(); }}
          />
        </Modal>
      )}
      {openId && <AppointmentDetail id={openId} onClose={() => setOpenId(null)} onChanged={refreshAll} />}
    </>
  );
}
