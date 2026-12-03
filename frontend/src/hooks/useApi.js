import { useCallback, useEffect, useRef, useState } from 'react';
import { api, errMsg } from '../services/api.js';

/** Loads GET data with loading / error state. `deps` re-triggers the request. */
export default function useApi(url, params, deps = []) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const alive = useRef(true);
  const key = JSON.stringify(params || {});
  const load = useCallback(() => {
    if (!url) return;
    setLoading(true); setError(null);
    api.get(url, params).then((d) => alive.current && setData(d)).catch((e) => alive.current && setError(errMsg(e))).finally(() => alive.current && setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [url, key, ...deps]);
  useEffect(() => { alive.current = true; load(); return () => { alive.current = false; }; }, [load]);
  return { data, loading, error, reload: load, setData };
}
