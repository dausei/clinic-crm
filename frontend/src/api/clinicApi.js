import { request } from './http';

export const clinicApi = {
  get: () => request('/clinic'),
  update: (body) => request('/clinic', { method: 'PUT', body }),

  branches: (query) => request('/branches', { query }),
  createBranch: (body) => request('/branches', { method: 'POST', body }),
  updateBranch: (id, body) => request(`/branches/${id}`, { method: 'PUT', body }),

  staff: (query) => request('/staff', { query }),
  createStaff: (body) => request('/staff', { method: 'POST', body }),
  updateStaff: (id, body) => request(`/staff/${id}`, { method: 'PUT', body }),
  deactivateStaff: (id) => request(`/staff/${id}`, { method: 'DELETE' }),

  dashboard: () => request('/dashboard'),
  audit: (query) => request('/audit', { query }),
};
