import { request } from './http';

export const catalogApi = {
  categories: () => request('/service-categories'),
  createCategory: (body) => request('/service-categories', { method: 'POST', body }),
  updateCategory: (id, body) => request(`/service-categories/${id}`, { method: 'PUT', body }),
  removeCategory: (id) => request(`/service-categories/${id}`, { method: 'DELETE' }),

  services: (query) => request('/services', { query }),
  createService: (body) => request('/services', { method: 'POST', body }),
  updateService: (id, body) => request(`/services/${id}`, { method: 'PUT', body }),
  removeService: (id) => request(`/services/${id}`, { method: 'DELETE' }),
};
