import { Link } from 'react-router-dom';

export default function NotFound() {
  return (
    <div className="auth-page">
      <div className="auth-card center">
        <h1>Страница не найдена</h1>
        <p className="muted">Такого адреса нет. Возможно, ссылка устарела.</p>
        <Link className="btn primary" to="/">На главную</Link>
      </div>
    </div>
  );
}
