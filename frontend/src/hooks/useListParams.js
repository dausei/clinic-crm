import { useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';

/**
 * Filters, search, sorting and page live in the URL (?q=...&page=2), so reload, back button
 * and shared links all restore exactly the same view.
 * `defaults` lists every supported param with its default value; defaults are not written to the URL.
 */
export function useListParams(defaults) {
  const [searchParams, setSearchParams] = useSearchParams();

  const params = useMemo(() => {
    const result = { ...defaults };
    Object.keys(defaults).forEach((key) => {
      const value = searchParams.get(key);
      if (value !== null) result[key] = value;
    });
    return result;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  const update = useCallback(
    (patch) => {
      setSearchParams(
        (prev) => {
          const next = new URLSearchParams(prev);
          Object.entries(patch).forEach(([key, value]) => {
            if (value === '' || value === null || value === undefined || value === defaults[key]) next.delete(key);
            else next.set(key, String(value));
          });
          // any filter change returns to the first page
          if (!('page' in patch)) next.delete('page');
          return next;
        },
        { replace: true },
      );
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [setSearchParams],
  );

  return [params, update];
}
