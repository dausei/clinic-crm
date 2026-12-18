import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { FormError, TextField } from '../components/ui';

export default function Signup() {
  const { signup, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ clinicName: '', fullName: '', email: '', phone: '', password: '' });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  if (isAuthenticated) return <Navigate to="/app" replace />;

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  const validate = () => {
    const next = {};
    if (!form.clinicName.trim()) next.clinicName = 'Укажите название клиники';
    if (!form.fullName.trim()) next.fullName = 'Укажите ваше имя';
    if (!/^\S+@\S+\.\S+$/.test(form.email)) next.email = 'Введите корректный email';
    if (form.password.length < 8) next.password = 'Минимум 8 символов';
    else if (!/[A-Za-zА-Яа-я]/.test(form.password) || !/\d/.test(form.password)) next.password = 'Нужна хотя бы одна буква и одна цифра';
    setErrors(next);
    return Object.keys(next).length === 0;
  };

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    if (!validate()) return;
    setBusy(true);
    try {
      await signup({ ...form, phone: form.phone || null });
      navigate('/app', { replace: true });
    } catch (err) {
      setError(err);
      if (err.fieldErrors) setErrors(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-page">
      <form className="auth-card" onSubmit={submit} noValidate>
        <Link to="/" className="brand-inline"><span className="brand-mark" aria-hidden="true">+</span> Clinic CRM</Link>
        <h1>Регистрация клиники</h1>
        <p className="muted">Вы станете владельцем и сможете добавить администраторов и врачей.</p>
        <TextField label="Название клиники" value={form.clinicName} onChange={set('clinicName')} error={errors.clinicName} />
        <TextField label="Ваше имя" autoComplete="name" value={form.fullName} onChange={set('fullName')} error={errors.fullName} />
        <TextField label="Email" type="email" autoComplete="username" value={form.email} onChange={set('email')} error={errors.email} />
        <TextField label="Телефон (необязательно)" type="tel" autoComplete="tel" value={form.phone} onChange={set('phone')} error={errors.phone} />
        <TextField label="Пароль" type="password" autoComplete="new-password" value={form.password} onChange={set('password')} error={errors.password} hint="Не короче 8 символов, буквы и цифры" />
        <FormError error={error && !error.fieldErrors?.email && !error.fieldErrors?.password ? error : null} />
        <button className="btn primary block" type="submit" disabled={busy}>{busy ? 'Создаём…' : 'Создать клинику'}</button>
        <p className="muted center">
          Уже есть аккаунт? <Link to="/login">Войти</Link>
        </p>
      </form>
    </div>
  );
}
