import { clinicApi } from '../api/clinicApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { EmptyState, ErrorBox, Loading, PageHeader, Pagination, SelectField, TextField } from '../components/ui';
import { formatInstant } from '../utils/format';
import { ACTION_LABELS, ENTITY_LABELS } from '../utils/labels';

const DEFAULTS = { entityType: '', action: '', from: '', to: '', page: '1' };

export default function Audit() {
  const [p, update] = useListParams(DEFAULTS);
  const list = useAsync(
    () => clinicApi.audit({ entityType: p.entityType, action: p.action, from: p.from, to: p.to, page: p.page, size: 25, sort: 'createdAt,desc' }),
    [p.entityType, p.action, p.from, p.to, p.page],
  );
  const hasFilters = p.entityType || p.action || p.from || p.to;

  return (
    <>
      <PageHeader title="Журнал действий" subtitle="Кто и что изменил в системе. Записи нельзя удалить или изменить." />
      <div className="filters">
        <SelectField label="Объект" value={p.entityType} onChange={(e) => update({ entityType: e.target.value })}>
          <option value="">Все</option>
          {Object.entries(ENTITY_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </SelectField>
        <SelectField label="Действие" value={p.action} onChange={(e) => update({ action: e.target.value })}>
          <option value="">Все</option>
          {Object.entries(ACTION_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </SelectField>
        <TextField label="С даты" type="date" value={p.from} onChange={(e) => update({ from: e.target.value })} />
        <TextField label="По дату" type="date" value={p.to} onChange={(e) => update({ to: e.target.value })} />
        {hasFilters && <button type="button" className="btn small" onClick={() => update({ entityType: '', action: '', from: '', to: '' })}>Сбросить</button>}
      </div>

      {list.loading && !list.data && <Loading />}
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.data?.items.length === 0 && <EmptyState title="Записей нет">Попробуйте изменить фильтры.</EmptyState>}
      {list.data?.items.length > 0 && (
        <div className="table-wrap" aria-busy={list.loading}>
          <table>
            <thead><tr><th>Время</th><th>Кто</th><th>Действие</th><th>Объект</th><th>Детали</th></tr></thead>
            <tbody>
              {list.data.items.map((a) => (
                <tr key={a.id}>
                  <td>{formatInstant(a.createdAt)}</td>
                  <td>{a.actor}</td>
                  <td>{ACTION_LABELS[a.action] || a.action}</td>
                  <td>{ENTITY_LABELS[a.entityType] || a.entityType}{a.entityId ? ` #${a.entityId}` : ''}</td>
                  <td className="muted">{a.details || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {list.data && <Pagination page={list.data.page} totalPages={list.data.totalPages} totalItems={list.data.totalItems} onPage={(page) => update({ page })} />}
    </>
  );
}
