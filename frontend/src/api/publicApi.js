import { publicRequest } from './http';

// Guest endpoints: no token, scoped by the clinic's public slug.
const base = (slug) => `/public/clinics/${encodeURIComponent(slug)}`;

export const publicApi = {
  clinic: (slug) => publicRequest(base(slug)),
  services: (slug, query) => publicRequest(`${base(slug)}/services`, { query }),
  doctors: (slug) => publicRequest(`${base(slug)}/doctors`),
  slots: (slug, query) => publicRequest(`${base(slug)}/slots`, { query }),
  book: (slug, body) => publicRequest(`${base(slug)}/booking-requests`, { method: 'POST', body }),
};
