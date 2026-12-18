import { useState } from 'react';
import { Link } from 'react-router-dom';
import { clientsApi } from '../api/clientsApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import ClientForm from '../components/ClientForm';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { EmptyState, ErrorBox, Loading, PageHeader, Pagination, SearchInput, SelectField } from '../components/ui';
import { formatDate } from '../utils/format';

const DEFAULTS = { q: '', tag: '', sort: 'name', dir: 'asc', page: '1' };

export default function Clients() {
  const { isManager } = useAuth();
  const toast = useToast();
  const [p, update] = useListParams(DEFAULTS);
  const [creating, setCreating] = useState(false);

  const tags = useAsync(() => clientsApi.tags(), []);
  const list = useAsync(
    () => clientsApi.list({ q: p.q, tag: p.tag, sort: `${p.sort},${p.dir}`, page: p.page, size: 15 }),
    [p.q, p.tag, p.sort, p.dir, p.page],
  );
  const hasFilters = p.q || p.tag;

  return (
    <>
      <PageHeader title="Клиенты" subtitle="База пациентов клиники">
        {isManager && <button type="button" className="btn primary" onClick={() => setCreating(true)}>+ Новый клиент</button>}
      </PageHeader>

      <div className="filters">
        <SearchInput value={p.q} onSearch={(q) => update({ q })} placeholder="Имя, телефон или email" label="Поиск клиента" />
        <SelectField label="Метка" value={p.tag} onChange={(e) => update({ tag: e.target.value })}>
          <option value="">Все</option>
          {(tags.data || []).map((t) => <option key={t} value={t}>{t}</option>)}
        </SelectField>
        <SelectField label="Сортировка" value={`${p.sort},${p.dir}`} onChange={(e) => { const [sort, dir] = e.target.value.split(','); update({ sort, dir }); }}>
          <option value="name,asc">По имени (А–Я)</option>
          <option value="name,desc">По имени (Я–А)</option>
          <option value="createdAt,desc">Сначала новые</option>
          <option value="createdAt,asc">Сначала старые</option>
        </SelectField>
        {hasFilters && <button type="button" className="btn small" onClick={() => update({ q: '', tag: '' })}>Сбросить</button>}
      </div>

      {list.loading && !list.data && <Loading />}
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.data && list.data.items.length === 0 && (
        <EmptyState title={hasFilters ? 'Клиенты не найдены' : 'В базе пока нет клиентов'}>
          {hasFilters ? 'Измените запрос или сбросьте фильтры.' : isManager ? 'Добавьте первого клиента кнопкой выше.' : 'Клиенты появятся здесь после первых записей.'}
        </EmptyState>
      )}
      {list.data && list.data.items.length > 0 && (
        <div className="table-wrap" aria-busy={list.loading}>
          <table>
            <thead><tr><th>Клиент</th><th>Телефон</th><th>Метки</th><th>Источник</th><th>Добавлен</th></tr></thead>
            <tbody>
              {list.data.items.map((c) => (
                <tr key={c.id}>
                  <td><Link to={`/app/clients/${c.id}`}>{c.fullName}</Link></td>
                  <td><a href={`tel:${c.phone}`}>{c.phone}</a></td>
                  <td>{c.tags.map((t) => <span key={t} className="tag">{t}</span>)}</td>
                  <td>{c.source || '—'}</td>
                  <td>{formatDate(c.createdAt.slice(0, 10))}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {list.data && <Pagination page={list.data.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={(page) => update({ page })} />}

      {creating && (
        <Modal title="Новый клиент" onClose={() => setCreating(false)}>
          <ClientForm
            onCancel={() => setCreating(false)}
            onSaved={() => { setCreating(false); toast('Клиент добавлен'); list.reload(); tags.reload(); }}
          />
        </Modal>
      )}
    </>
  );
}
