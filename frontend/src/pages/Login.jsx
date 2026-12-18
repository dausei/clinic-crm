import { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { FormError, TextField } from '../components/ui';

export default function Login() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const target = location.state?.from || '/app';

  if (isAuthenticated) return <Navigate to={target} replace />;

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      await login(form);
      navigate(target, { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={submit}>
        <Link to="/" className="brand-inline"><span className="brand-mark" aria-hidden="true">+</span> Clinic CRM</Link>
        <h1>Вход для сотрудников</h1>
        <TextField label="Email" type="email" autoComplete="username" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <TextField label="Пароль" type="password" autoComplete="current-password" required value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        <FormError error={error} />
        <button className="btn primary block" type="submit" disabled={busy}>{busy ? 'Входим…' : 'Войти'}</button>
        <p className="muted center">
          Нет аккаунта? <Link to="/signup">Зарегистрировать клинику</Link>
        </p>
        <p className="muted center small">Сотрудников добавляет владелец клиники в разделе «Сотрудники».</p>
      </form>
    </div>
  );
}
