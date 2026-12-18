import { useState } from 'react';
import { Link } from 'react-router-dom';
import { appointmentsApi } from '../api/appointmentsApi';
import { useAsync } from '../hooks/useAsync';
import { useAuth } from '../auth/AuthContext';
import Modal from './Modal';
import AppointmentForm from './AppointmentForm';
import ConfirmButton from './ConfirmButton';
import { useToast } from './Toast';
import { ErrorBox, FormError, Loading, StatusBadge } from './ui';
import { formatDate, formatInstant, money, splitLocal } from '../utils/format';
import { SOURCE_LABELS, STATUS_ACTIONS } from '../utils/labels';

const DOCTOR_ALLOWED = ['ARRIVED', 'COMPLETED'];

/** Modal with one appointment: details, status actions, edit and delete. */
export default function AppointmentDetail({ id, onClose, onChanged }) {
  const { clinic, isManager, isDoctor } = useAuth();
  const toast = useToast();
  const { data: appt, error, loading, reload } = useAsync(() => appointmentsApi.get(id), [id]);
  const [editing, setEditing] = useState(false);
  const [actionError, setActionError] = useState(null);

  const changeStatus = async (status) => {
    setActionError(null);
    try {
      await appointmentsApi.setStatus(id, status);
      toast('Статус обновлён');
      onChanged();
      reload();
    } catch (e) {
      setActionError(e);
    }
  };

  const remove = async () => {
    try {
      await appointmentsApi.remove(id);
      toast('Запись удалена');
      onChanged();
      onClose();
    } catch (e) {
      setActionError(e);
    }
  };

  if (editing && appt) {
    const { date, time } = splitLocal(appt.startsAt);
    return (
      <Modal title="Изменить запись" onClose={onClose} wide>
        <AppointmentForm
          initial={{
            id: appt.id,
            client: { id: appt.client.id, fullName: appt.client.fullName, phone: appt.client.phone },
            doctorId: appt.doctor.id,
            serviceId: appt.service.id,
            branchId: appt.branch.id,
            date,
            time,
            comment: appt.comment || '',
          }}
          onCancel={() => setEditing(false)}
          onSaved={() => {
            toast('Запись сохранена');
            setEditing(false);
            onChanged();
            reload();
          }}
        />
      </Modal>
    );
  }

  const actions = (appt?.allowedNextStatuses || []).filter((s) => !isDoctor || DOCTOR_ALLOWED.includes(s));

  return (
    <Modal title="Запись" onClose={onClose}>
      {loading && <Loading />}
      <ErrorBox error={error} onRetry={reload} />
      {appt && (
        <div className="detail">
          <div className="detail-head">
            <StatusBadge status={appt.status} />
            <span className="muted">{SOURCE_LABELS[appt.source]}</span>
          </div>
          <dl className="facts">
            <dt>Когда</dt>
            <dd>
              {formatDate(splitLocal(appt.startsAt).date)}, {splitLocal(appt.startsAt).time}–{splitLocal(appt.endsAt).time}
            </dd>
            <dt>Клиент</dt>
            <dd>
              <Link to={`/app/clients/${appt.client.id}`} onClick={onClose}>
                {appt.client.fullName}
              </Link>
              <br />
              <a href={`tel:${appt.client.phone}`}>{appt.client.phone}</a>
            </dd>
            <dt>Услуга</dt>
            <dd>
              {appt.service.name} · {appt.service.durationMinutes} мин
            </dd>
            <dt>Стоимость</dt>
            <dd>{money(appt.price, clinic.currency)}</dd>
            <dt>Врач</dt>
            <dd>
              {appt.doctor.fullName}
              {appt.doctor.specialty ? ` · ${appt.doctor.specialty}` : ''}
            </dd>
            <dt>Филиал</dt>
            <dd>{appt.branch.name}</dd>
            {appt.comment && (
              <>
                <dt>Комментарий</dt>
                <dd>{appt.comment}</dd>
              </>
            )}
            <dt>Создана</dt>
            <dd>{formatInstant(appt.createdAt)}</dd>
          </dl>

          <FormError error={actionError} />

          {actions.length > 0 && (
            <div className="row-actions" role="group" aria-label="Действия со статусом">
              {actions.map((s) =>
                s === 'CANCELLED' || s === 'NO_SHOW' ? (
                  <ConfirmButton key={s} className="btn" confirmLabel={`Да, ${STATUS_ACTIONS[s].toLowerCase()}`} onConfirm={() => changeStatus(s)}>
                    {STATUS_ACTIONS[s]}
                  </ConfirmButton>
                ) : (
                  <button key={s} type="button" className="btn primary" onClick={() => changeStatus(s)}>
                    {STATUS_ACTIONS[s]}
                  </button>
                ),
              )}
            </div>
          )}

          {isManager && (
            <div className="row-actions end">
              {appt.editable && (
                <button type="button" className="btn" onClick={() => setEditing(true)}>
                  Изменить / перенести
                </button>
              )}
              <ConfirmButton onConfirm={remove}>Удалить</ConfirmButton>
            </div>
          )}
        </div>
      )}
    </Modal>
  );
}
