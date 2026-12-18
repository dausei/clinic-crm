import { request } from './http';

export const clientsApi = {
  list: (query) => request('/clients', { query }),
  tags: () => request('/clients/tags'),
  get: (id) => request(`/clients/${id}`),
  history: (id, query) => request(`/clients/${id}/appointments`, { query }),
  create: (body) => request('/clients', { method: 'POST', body }),
  update: (id, body) => request(`/clients/${id}`, { method: 'PUT', body }),
  remove: (id) => request(`/clients/${id}`, { method: 'DELETE' }),
};
