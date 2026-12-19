import { useCallback, useEffect, useRef, useState } from "react";
import { api, type AppState, type Lang } from "./api";

/** Loads /api/state and refreshes it every `pollMs`. */
export function useAppState(pollMs = 0) {
  const [state, setState] = useState<AppState | null>(null);
  const [error, setError] = useState(false);
  const alive = useRef(true);

  const refresh = useCallback(async () => {
    try {
      const s = await api.state();
      if (alive.current) {
        setState(s);
        setError(false);
      }
    } catch {
      if (alive.current) setError(true);
    }
  }, []);

  useEffect(() => {
    alive.current = true;
    refresh();
    const id = pollMs ? window.setInterval(refresh, pollMs) : undefined;
    return () => {
      alive.current = false;
      if (id) window.clearInterval(id);
    };
  }, [refresh, pollMs]);

  return { state, error, refresh };
}

const KEY = "saathi.lang";

/** The elder's chosen language, remembered on this phone. Falls back to her profile language. */
export function useLang(profileLang?: Lang): [Lang, (l: Lang) => void] {
  const [lang, setLangState] = useState<Lang | null>(() => (localStorage.getItem(KEY) as Lang | null) ?? null);
  const setLang = useCallback((l: Lang) => {
    localStorage.setItem(KEY, l);
    setLangState(l);
  }, []);
  return [lang ?? profileLang ?? "bn", setLang];
}
