import { useState } from 'react';
import { catalogApi } from '../api/catalogApi';
import { useAsync } from '../hooks/useAsync';
import { useListParams } from '../hooks/useListParams';
import { useAuth } from '../auth/AuthContext';
import ConfirmButton from '../components/ConfirmButton';
import Modal from '../components/Modal';
import { useToast } from '../components/Toast';
import { CheckField, EmptyState, ErrorBox, FormError, Loading, PageHeader, Pagination, SearchInput, SelectField, TextAreaField, TextField } from '../components/ui';
import { money } from '../utils/format';

const DEFAULTS = { q: '', categoryId: '', active: '', sort: 'name', dir: 'asc', page: '1' };

export default function Services() {
  const { clinic, isManager } = useAuth();
  const toast = useToast();
  const [p, update] = useListParams(DEFAULTS);
  const [editing, setEditing] = useState(null); // {} = new, service = edit
  const [showCategories, setShowCategories] = useState(false);

  const categories = useAsync(() => catalogApi.categories(), []);
  const list = useAsync(
    () => catalogApi.services({ q: p.q, categoryId: p.categoryId, active: p.active, sort: `${p.sort},${p.dir}`, page: p.page, size: 15 }),
    [p.q, p.categoryId, p.active, p.sort, p.dir, p.page],
  );
  const hasFilters = p.q || p.categoryId || p.active;

  const remove = async (s) => {
    try {
      await catalogApi.removeService(s.id);
      toast('Услуга удалена');
      list.reload();
    } catch (e) {
      toast(e.message, 'error');
    }
  };

  return (
    <>
      <PageHeader title="Услуги и цены" subtitle="Прайс-лист клиники">
        {isManager && (
          <>
            <button type="button" className="btn" onClick={() => setShowCategories(true)}>Категории</button>
            <button type="button" className="btn primary" onClick={() => setEditing({})}>+ Новая услуга</button>
          </>
        )}
      </PageHeader>

      <div className="filters">
        <SearchInput value={p.q} onSearch={(q) => update({ q })} placeholder="Название услуги" label="Поиск услуги" />
        <SelectField label="Категория" value={p.categoryId} onChange={(e) => update({ categoryId: e.target.value })}>
          <option value="">Все</option>
          {(categories.data || []).map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
        </SelectField>
        <SelectField label="Статус" value={p.active} onChange={(e) => update({ active: e.target.value })}>
          <option value="">Все</option>
          <option value="true">Активные</option>
          <option value="false">Отключённые</option>
        </SelectField>
        <SelectField label="Сортировка" value={`${p.sort},${p.dir}`} onChange={(e) => { const [sort, dir] = e.target.value.split(','); update({ sort, dir }); }}>
          <option value="name,asc">По названию</option>
          <option value="price,asc">Сначала дешёвые</option>
          <option value="price,desc">Сначала дорогие</option>
          <option value="duration,asc">Короткие сначала</option>
          <option value="createdAt,desc">Сначала новые</option>
        </SelectField>
        {hasFilters && <button type="button" className="btn small" onClick={() => update({ q: '', categoryId: '', active: '' })}>Сбросить</button>}
      </div>

      {list.loading && !list.data && <Loading />}
      <ErrorBox error={list.error} onRetry={list.reload} />
      {list.data?.items.length === 0 && (
        <EmptyState title={hasFilters ? 'Услуги не найдены' : 'Прайс-лист пуст'}>
          {!hasFilters && isManager ? 'Добавьте первую услугу — без неё нельзя создать запись.' : 'Измените фильтры.'}
        </EmptyState>
      )}
      {list.data?.items.length > 0 && (
        <div className="table-wrap" aria-busy={list.loading}>
          <table>
            <thead><tr><th>Услуга</th><th>Категория</th><th>Длительность</th><th>Цена</th><th>Статус</th>{isManager && <th><span className="sr-only">Действия</span></th>}</tr></thead>
            <tbody>
              {list.data.items.map((s) => (
                <tr key={s.id} className={s.active ? '' : 'inactive'}>
                  <td><strong>{s.name}</strong>{s.description && <><br /><small className="muted">{s.description}</small></>}</td>
                  <td>{s.categoryName || '—'}</td>
                  <td>{s.durationMinutes} мин</td>
                  <td>{money(s.price, clinic.currency)}</td>
                  <td>{s.active ? 'Активна' : 'Отключена'}</td>
                  {isManager && (
                    <td className="actions">
                      <button type="button" className="btn small" onClick={() => setEditing(s)}>Изменить</button>
                      <ConfirmButton className="btn small danger" onConfirm={() => remove(s)}>Удалить</ConfirmButton>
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
        <Modal title={editing.id ? 'Изменить услугу' : 'Новая услуга'} onClose={() => setEditing(null)}>
          <ServiceForm
            service={editing.id ? editing : null}
            categories={categories.data || []}
            onCancel={() => setEditing(null)}
            onSaved={() => { setEditing(null); toast('Услуга сохранена'); list.reload(); }}
          />
        </Modal>
      )}
      {showCategories && (
        <Modal title="Категории услуг" onClose={() => { setShowCategories(false); list.reload(); }}>
          <Categories categories={categories.data || []} reload={categories.reload} />
        </Modal>
      )}
    </>
  );
}

function ServiceForm({ service, categories, onSaved, onCancel }) {
  const [form, setForm] = useState({
    name: service?.name || '',
    categoryId: service?.categoryId || '',
    description: service?.description || '',
    price: service?.price ?? '',
    durationMinutes: service?.durationMinutes ?? 60,
    active: service?.active ?? true,
  });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setServerError(null);
    const next = {};
    if (!form.name.trim()) next.name = 'Укажите название';
    if (form.price === '' || Number(form.price) < 0) next.price = 'Укажите цену (0 или больше)';
    const d = Number(form.durationMinutes);
    if (!Number.isInteger(d) || d < 5 || d > 600) next.durationMinutes = 'От 5 до 600 минут';
    setErrors(next);
    if (Object.keys(next).length) return;
    const body = {
      name: form.name,
      categoryId: form.categoryId ? Number(form.categoryId) : null,
      description: form.description || null,
      price: Number(form.price),
      durationMinutes: d,
      active: form.active,
    };
    setBusy(true);
    try {
      if (service) await catalogApi.updateService(service.id, body);
      else await catalogApi.createService(body);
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
      <TextField label="Название" value={form.name} onChange={set('name')} error={errors.name} autoFocus />
      <SelectField label="Категория" value={form.categoryId} onChange={set('categoryId')}>
        <option value="">Без категории</option>
        {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
      </SelectField>
      <div className="grid-2">
        <TextField label="Цена" type="number" min="0" step="100" value={form.price} onChange={set('price')} error={errors.price} />
        <TextField label="Длительность, мин" type="number" min="5" max="600" step="5" value={form.durationMinutes} onChange={set('durationMinutes')} error={errors.durationMinutes} />
      </div>
      <TextAreaField label="Описание" value={form.description} onChange={set('description')} maxLength={4000} />
      <CheckField label="Услуга активна (доступна для записи)" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} />
      <FormError error={serverError && !Object.keys(errors).length ? serverError : null} />
      <div className="row-actions end">
        <button type="button" className="btn" onClick={onCancel}>Отмена</button>
        <button type="submit" className="btn primary" disabled={busy}>{busy ? 'Сохраняем…' : 'Сохранить'}</button>
      </div>
    </form>
  );
}

function Categories({ categories, reload }) {
  const toast = useToast();
  const [name, setName] = useState('');
  const [renaming, setRenaming] = useState(null);
  const [error, setError] = useState(null);

  const run = async (fn, ok) => {
    setError(null);
    try {
      await fn();
      if (ok) toast(ok);
      reload();
      return true;
    } catch (e) {
      setError(e);
      return false;
    }
  };

  return (
    <div className="form">
      <FormError error={error} />
      {categories.length === 0 && <EmptyState title="Категорий пока нет" />}
      <ul className="list plain">
        {categories.map((c) => (
          <li key={c.id} className="cat-row">
            {renaming?.id === c.id ? (
              <>
                <TextField label="Название" className="grow" value={renaming.name} onChange={(e) => setRenaming({ ...renaming, name: e.target.value })} />
                <button type="button" className="btn small primary" onClick={async () => (await run(() => catalogApi.updateCategory(c.id, { name: renaming.name, sortOrder: c.sortOrder }), 'Категория переименована')) && setRenaming(null)}>Сохранить</button>
                <button type="button" className="btn small" onClick={() => setRenaming(null)}>Отмена</button>
              </>
            ) : (
              <>
                <span className="grow">{c.name}</span>
                <button type="button" className="btn small" onClick={() => setRenaming({ id: c.id, name: c.name })}>Переименовать</button>
                <ConfirmButton className="btn small danger" onConfirm={() => run(() => catalogApi.removeCategory(c.id), 'Категория удалена')}>Удалить</ConfirmButton>
              </>
            )}
          </li>
        ))}
      </ul>
      <form className="inline-form" onSubmit={async (e) => { e.preventDefault(); if (name.trim() && (await run(() => catalogApi.createCategory({ name, sortOrder: categories.length }), 'Категория добавлена'))) setName(''); }}>
        <label htmlFor="new-cat" className="sr-only">Новая категория</label>
        <input id="new-cat" value={name} onChange={(e) => setName(e.target.value)} placeholder="Новая категория" maxLength={120} />
        <button type="submit" className="btn primary" disabled={!name.trim()}>Добавить</button>
      </form>
    </div>
  );
}
