import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authApi } from '../api/authApi';
import { useAuth } from '../auth/AuthContext';
import { useToast } from '../components/Toast';
import { FormError, PageHeader, TextField } from '../components/ui';
import { ROLE_LABELS } from '../utils/labels';

export default function Profile() {
  const { user, reload, logout } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  const [profile, setProfile] = useState({ fullName: user.fullName, phone: user.phone || '' });
  const [profileError, setProfileError] = useState(null);
  const [pw, setPw] = useState({ currentPassword: '', newPassword: '' });
  const [pwErrors, setPwErrors] = useState({});
  const [pwError, setPwError] = useState(null);

  const saveProfile = async (e) => {
    e.preventDefault();
    setProfileError(null);
    if (!profile.fullName.trim()) return setProfileError(new Error('Укажите имя'));
    try {
      await authApi.updateProfile({ fullName: profile.fullName, phone: profile.phone || null });
      await reload();
      return toast('Профиль обновлён');
    } catch (err) {
      return setProfileError(err);
    }
  };

  const changePassword = async (e) => {
    e.preventDefault();
    setPwError(null);
    const next = {};
    if (!pw.currentPassword) next.currentPassword = 'Введите текущий пароль';
    if (pw.newPassword.length < 8 || !/\d/.test(pw.newPassword) || !/[A-Za-zА-Яа-я]/.test(pw.newPassword)) next.newPassword = 'Минимум 8 символов, буквы и цифры';
    setPwErrors(next);
    if (Object.keys(next).length) return;
    try {
      await authApi.changePassword(pw);
      toast('Пароль изменён. Войдите заново.');
      await logout();
      navigate('/login', { replace: true });
    } catch (err) {
      setPwError(err);
    }
  };

  return (
    <>
      <PageHeader title="Мой профиль" subtitle={`${ROLE_LABELS[user.role]} · ${user.email}`} />
      <form className="panel form narrow" onSubmit={saveProfile} noValidate>
        <h2>Данные</h2>
        <TextField label="ФИО" value={profile.fullName} onChange={(e) => setProfile({ ...profile, fullName: e.target.value })} />
        <TextField label="Телефон" type="tel" value={profile.phone} onChange={(e) => setProfile({ ...profile, phone: e.target.value })} />
        <FormError error={profileError} />
        <div className="row-actions end"><button className="btn primary" type="submit">Сохранить</button></div>
      </form>

      <form className="panel form narrow" onSubmit={changePassword} noValidate>
        <h2>Смена пароля</h2>
        <TextField label="Текущий пароль" type="password" autoComplete="current-password" value={pw.currentPassword} onChange={(e) => setPw({ ...pw, currentPassword: e.target.value })} error={pwErrors.currentPassword} />
        <TextField label="Новый пароль" type="password" autoComplete="new-password" value={pw.newPassword} onChange={(e) => setPw({ ...pw, newPassword: e.target.value })} error={pwErrors.newPassword} hint="После смены пароля все устройства будут разлогинены" />
        <FormError error={pwError} />
        <div className="row-actions end"><button className="btn primary" type="submit">Сменить пароль</button></div>
      </form>
    </>
  );
}
