import { useCallback, useEffect, useState } from 'react';

export type SectionState<T> =
  | { status: 'loading' }
  | { status: 'error' }
  | { status: 'ok'; data: T };

/**
 * 홈 섹션 하나를 독립적으로 불러온다. 실패해도 다른 섹션에 영향이 없도록
 * 섹션마다 따로 쓰고, reload로 그 섹션만 다시 시도한다.
 * enabled=false면 요청하지 않는다(로그아웃 상태).
 */
export function useSection<T>(load: () => Promise<T>, enabled = true) {
  const [state, setState] = useState<SectionState<T>>({ status: 'loading' });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    if (!enabled) return;
    let cancelled = false;
    setState({ status: 'loading' });
    load()
      .then((data) => !cancelled && setState({ status: 'ok', data }))
      .catch(() => !cancelled && setState({ status: 'error' }));
    return () => {
      cancelled = true;
    };
    // load는 모듈 수준 함수만 넘긴다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, attempt]);

  const reload = useCallback(() => setAttempt((n) => n + 1), []);
  /** 낙관적 갱신 등 로컬에서 데이터만 바꿀 때 */
  const update = useCallback(
    (fn: (prev: T) => T) => setState((s) => (s.status === 'ok' ? { status: 'ok', data: fn(s.data) } : s)),
    [],
  );

  return { state, reload, update };
}
