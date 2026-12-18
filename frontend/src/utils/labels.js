export const STATUS_LABELS = {
  REQUESTED: 'Заявка',
  CONFIRMED: 'Подтверждена',
  ARRIVED: 'Пришёл',
  COMPLETED: 'Завершена',
  CANCELLED: 'Отменена',
  NO_SHOW: 'Не пришёл',
};

/** Label of the action button that moves an appointment to this status. */
export const STATUS_ACTIONS = {
  CONFIRMED: 'Подтвердить',
  ARRIVED: 'Пациент пришёл',
  COMPLETED: 'Завершить визит',
  CANCELLED: 'Отменить',
  NO_SHOW: 'Не пришёл',
};

export const ROLE_LABELS = { OWNER: 'Владелец', ADMIN: 'Администратор', DOCTOR: 'Врач' };
export const SOURCE_LABELS = { STAFF: 'Администратор', ONLINE: 'Онлайн-запись' };

export const ACTION_LABELS = {
  CREATE: 'Создание',
  UPDATE: 'Изменение',
  DELETE: 'Удаление',
  STATUS: 'Смена статуса',
  DEACTIVATE: 'Деактивация',
  LOGIN: 'Вход',
  SIGNUP: 'Регистрация',
  CHANGE_PASSWORD: 'Смена пароля',
  ONLINE_REQUEST: 'Онлайн-заявка',
};

export const ENTITY_LABELS = {
  CLINIC: 'Клиника',
  BRANCH: 'Филиал',
  STAFF: 'Сотрудник',
  USER: 'Пользователь',
  CLIENT: 'Клиент',
  CATEGORY: 'Категория',
  SERVICE: 'Услуга',
  APPOINTMENT: 'Запись',
};

export const TIMEZONES = ['Asia/Almaty', 'Asia/Aqtau', 'Asia/Aqtobe', 'Asia/Oral', 'Asia/Qostanay', 'Europe/Moscow', 'Asia/Tashkent', 'Asia/Bishkek', 'UTC'];
