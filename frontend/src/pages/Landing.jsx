import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

export default function Landing() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [slug, setSlug] = useState('');

  const goToClinic = (e) => {
    e.preventDefault();
    const clean = slug.trim().toLowerCase().replace(/^.*\/c\//, '').replace(/[^a-z0-9-]/g, '');
    if (clean) navigate(`/c/${clean}`);
  };

  return (
    <div className="public-shell">
      <header className="public-header">
        <Link to="/" className="brand-inline">
          <span className="brand-mark" aria-hidden="true">+</span> Clinic CRM
        </Link>
        <nav aria-label="Аккаунт">
          {isAuthenticated ? (
            <Link className="btn primary" to="/app">Открыть CRM</Link>
          ) : (
            <>
              <Link className="btn" to="/login">Войти</Link>
              <Link className="btn primary" to="/signup">Зарегистрировать клинику</Link>
            </>
          )}
        </nav>
      </header>

      <main className="landing">
        <section className="hero">
          <h1>Записи, клиенты и услуги клиники — в одном месте</h1>
          <p className="lead">
            Расписание по врачам без накладок, карточки клиентов с историей визитов, прайс-лист и онлайн-запись для пациентов.
          </p>
        </section>

        <div className="audience-grid">
          <section className="panel" aria-labelledby="for-patients">
            <h2 id="for-patients">Я пациент</h2>
            <p className="muted">Запишитесь на приём без звонка. Введите адрес страницы вашей клиники — его можно взять на сайте или у администратора.</p>
            <form onSubmit={goToClinic} className="inline-form">
              <label htmlFor="slug" className="sr-only">Адрес клиники</label>
              <input id="slug" value={slug} onChange={(e) => setSlug(e.target.value)} placeholder="например, estel-cosmetology" />
              <button className="btn primary" type="submit" disabled={!slug.trim()}>Перейти к записи</button>
            </form>
          </section>

          <section className="panel" aria-labelledby="for-clinics">
            <h2 id="for-clinics">Я представляю клинику</h2>
            <ul className="ticks">
              <li>Календарь врачей с защитой от двойных записей</li>
              <li>Роли: владелец, администратор, врач — у каждого свои права</li>
              <li>Заявки с онлайн-записи подтверждаются в один клик</li>
              <li>Журнал действий: кто и что изменил</li>
            </ul>
            {!isAuthenticated && (
              <Link className="btn primary" to="/signup">Начать работу</Link>
            )}
          </section>
        </div>
      </main>
    </div>
  );
}
