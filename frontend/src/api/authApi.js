import { publicRequest, request, tokenStore } from './http';

export const authApi = {
  async signup(payload) {
    const data = await publicRequest('/auth/signup', { method: 'POST', body: payload });
    tokenStore.set(data);
    return data;
  },
  async login(payload) {
    const data = await publicRequest('/auth/login', { method: 'POST', body: payload });
    tokenStore.set(data);
    return data;
  },
  async logout() {
    const tokens = tokenStore.get();
    tokenStore.clear();
    if (tokens?.refreshToken) {
      // best effort: the session is gone locally either way
      await publicRequest('/auth/logout', { method: 'POST', body: { refreshToken: tokens.refreshToken } }).catch(() => {});
    }
  },
  hasSession: () => Boolean(tokenStore.get()),
  me: () => request('/auth/me'),
  updateProfile: (payload) => request('/auth/me', { method: 'PATCH', body: payload }),
  changePassword: (payload) => request('/auth/change-password', { method: 'POST', body: payload }),
};
