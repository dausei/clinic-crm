// The API sends clinic-local times as "2026-12-17T14:30:00" (no timezone), so we read them as plain text
// and never convert through Date/UTC. That keeps what the receptionist sees equal to what the server stored.

export function splitLocal(dateTime) {
  const [date, time = '00:00:00'] = String(dateTime).split('T');
  return { date, time: time.slice(0, 5) };
}

export const minutesOfDay = (hhmm) => {
  const [h, m] = hhmm.split(':').map(Number);
  return h * 60 + m;
};

export const hhmmFromMinutes = (min) =>
  `${String(Math.floor(min / 60)).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`;

export const formatTime = (dateTime) => splitLocal(dateTime).time;

const dateFmt = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'long', year: 'numeric' });
const dateLongFmt = new Intl.DateTimeFormat('ru-RU', { weekday: 'long', day: 'numeric', month: 'long' });
const toDate = (isoDate) => {
  const [y, m, d] = isoDate.split('-').map(Number);
  return new Date(y, m - 1, d);
};

export const formatDate = (isoDate) => (isoDate ? dateFmt.format(toDate(isoDate)) : '');
export const formatDateLong = (isoDate) => (isoDate ? dateLongFmt.format(toDate(isoDate)) : '');
export const formatDateTime = (dateTime) => {
  const { date, time } = splitLocal(dateTime);
  return `${formatDate(date)}, ${time}`;
};

/** Instants from the API (createdAt) are real UTC timestamps; show them in the browser's timezone. */
export const formatInstant = (iso) =>
  iso
    ? new Date(iso).toLocaleString('ru-RU', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' })
    : '';

export function money(amount, currency = 'KZT') {
  try {
    return new Intl.NumberFormat('ru-RU', { style: 'currency', currency, maximumFractionDigits: 0 }).format(amount);
  } catch {
    return `${amount} ${currency}`;
  }
}

/** Today's date (YYYY-MM-DD) in the clinic's timezone. */
export function todayIn(timeZone) {
  return new Intl.DateTimeFormat('en-CA', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date());
}

export function addDays(isoDate, days) {
  const d = toDate(isoDate);
  d.setDate(d.getDate() + days);
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export const initials = (name = '') =>
  name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join('');
