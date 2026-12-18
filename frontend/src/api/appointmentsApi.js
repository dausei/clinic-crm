import { request } from './http';

export const appointmentsApi = {
  list: (query) => request('/appointments', { query }),
  get: (id) => request(`/appointments/${id}`),
  availability: (query) => request('/appointments/availability', { query }),
  create: (body) => request('/appointments', { method: 'POST', body }),
  update: (id, body) => request(`/appointments/${id}`, { method: 'PUT', body }),
  setStatus: (id, status) => request(`/appointments/${id}/status`, { method: 'PATCH', body: { status } }),
  remove: (id) => request(`/appointments/${id}`, { method: 'DELETE' }),
};
