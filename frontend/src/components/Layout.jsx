import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../utils/labels';
import { initials } from '../utils/format';

const NAV = [
  { to: '/app', label: 'Обзор', end: true },
  { to: '/app/calendar', label: 'Расписание' },
  { to: '/app/appointments', label: 'Записи' },
  { to: '/app/clients', label: 'Клиенты' },
  { to: '/app/services', label: 'Услуги и цены' },
  { to: '/app/staff', label: 'Сотрудники', roles: ['OWNER', 'ADMIN'] },
  { to: '/app/settings', label: 'Настройки', roles: ['OWNER'] },
  { to: '/app/audit', label: 'Журнал действий', roles: ['OWNER'] },
];

export default function Layout() {
  const { user, clinic, logout } = useAuth();
  const navigate = useNavigate();

  const onLogout = async () => {
    await logout();
    navigate('/', { replace: true });
  };

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main">
        Перейти к содержимому
      </a>
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">
            +
          </span>
          <div>
            <strong>{clinic.name}</strong>
            <small>Clinic CRM</small>
          </div>
        </div>
        <nav aria-label="Основное меню">
          {NAV.filter((n) => !n.roles || n.roles.includes(user.role)).map((n) => (
            <NavLink key={n.to} to={n.to} end={n.end} className={({ isActive }) => (isActive ? 'active' : '')}>
              {n.label}
            </NavLink>
          ))}
          {clinic.onlineBookingEnabled && (
            <a href={`/c/${clinic.slug}`} target="_blank" rel="noreferrer" className="external">
              Страница онлайн-записи ↗
            </a>
          )}
        </nav>
        <div className="sidebar-footer">
          <NavLink to="/app/profile" className="user-chip">
            <span className="avatar" aria-hidden="true">
              {initials(user.fullName)}
            </span>
            <span>
              <strong>{user.fullName}</strong>
              <small>{ROLE_LABELS[user.role]}</small>
            </span>
          </NavLink>
          <button type="button" className="btn small ghost" onClick={onLogout}>
            Выйти
          </button>
        </div>
      </aside>
      <main id="main" className="content" tabIndex={-1}>
        <Outlet />
      </main>
    </div>
  );
}
