import { useCallback, useEffect, useId, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { ApiError } from '../../api/client';

/** 400은 서버 메시지 그대로, 409(중복·참조)는 안내 문구, 그 외는 기본 문구 */
export function adminErrorMessage(err: unknown, fallback: string, conflict?: string) {
  if (err instanceof ApiError) {
    if (err.status === 409 && conflict) return conflict;
    if (err.status === 400 && err.code !== 'UNKNOWN') return err.message;
    if (err.code !== 'UNKNOWN') return err.message;
  }
  return fallback;
}

/** 저장 결과 등을 잠깐 보여 주는 안내 */
export function useNotice() {
  const [notice, setNoticeState] = useState<string | null>(null);
  const timer = useRef<number | undefined>(undefined);
  const setNotice = useCallback((msg: string | null) => {
    window.clearTimeout(timer.current);
    setNoticeState(msg);
    if (msg) timer.current = window.setTimeout(() => setNoticeState(null), 6000);
  }, []);
  useEffect(() => () => window.clearTimeout(timer.current), []);
  const view = notice ? (
    <p className="toast-success admin-notice" role="status">
      <span className="toast-check" aria-hidden="true">
        ✓
      </span>
      <span>{notice}</span>
    </p>
  ) : null;
  return { notice, setNotice, noticeView: view };
}

/** 열고 닫는 모달 껍데기 (네이티브 dialog). 닫기 전에 canClose가 false면 막는다 */
export function AdminDialog({
  title,
  onClose,
  canClose,
  wide,
  children,
}: {
  title: string;
  onClose: () => void;
  canClose?: () => boolean;
  wide?: boolean;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const d = ref.current;
    if (d && !d.open) d.showModal();
  }, []);

  function attemptClose() {
    if (canClose && !canClose()) return;
    ref.current?.close();
  }

  return (
    <dialog
      ref={ref}
      className={`admin-dialog ${wide ? 'wide' : ''}`}
      aria-labelledby={titleId}
      onClose={onClose}
      onCancel={(e) => {
        e.preventDefault();
        attemptClose();
      }}
      onClick={(e) => e.target === e.currentTarget && attemptClose()}
    >
      <div className="admin-dialog-body">
        <h2 id={titleId} className="admin-panel-title">
          {title}
        </h2>
        {children}
      </div>
    </dialog>
  );
}

/**
 * 폼 모달. 제출이 성공하면 닫고, ApiError는 폼 위에 보여 준다.
 * dirty면 닫기 전에 확인한다.
 */
export function FormDialog({
  title,
  submitLabel = '저장',
  onClose,
  onSubmit,
  dirty,
  invalid,
  wide,
  conflictMessage,
  children,
}: {
  title: string;
  submitLabel?: string;
  onClose: () => void;
  /** 성공하면 resolve. 실패하면 throw */
  onSubmit: () => Promise<void>;
  dirty: boolean;
  invalid?: boolean;
  wide?: boolean;
  conflictMessage?: string;
  children: ReactNode;
}) {
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState(false);

  const canClose = () => submitting === false && (done || !dirty || window.confirm('작성 중인 내용이 사라져요. 닫을까요?'));

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (invalid || submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      await onSubmit();
      setDone(true);
      onClose();
    } catch (err) {
      setError(adminErrorMessage(err, '저장하지 못했어요. 잠시 후 다시 시도해 주세요.', conflictMessage));
      setSubmitting(false);
    }
  }

  return (
    <AdminDialog title={title} onClose={() => (done ? onClose() : canClose() && onClose())} canClose={canClose} wide={wide}>
      <form className="form admin-form" onSubmit={submit}>
        {error && (
          <p className="error small admin-form-error" role="alert">
            {error}
          </p>
        )}
        {children}
        <div className="admin-dialog-actions">
          <button
            type="button"
            className="btn btn-secondary btn-sm"
            disabled={submitting}
            onClick={(e) => {
              if (!canClose()) return;
              // dialog 요소를 직접 닫아 onClose를 태운다
              (e.currentTarget.closest('dialog') as HTMLDialogElement | null)?.close();
            }}
          >
            취소
          </button>
          <button type="submit" className="btn btn-sm" disabled={invalid || submitting}>
            {submitting ? '저장하는 중…' : submitLabel}
          </button>
        </div>
      </form>
    </AdminDialog>
  );
}

/** 표시용 상태 뱃지 */
export function ActiveBadge({ active }: { active: boolean }) {
  return <span className={`badge ${active ? 'done' : 'muted-badge'}`}>{active ? '활성' : '비활성'}</span>;
}

/** 라벨 + 입력 한 줄. 힌트는 입력 아래 */
export function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <label className="admin-field">
      <span>{label}</span>
      {children}
      {hint && <small>{hint}</small>}
    </label>
  );
}

const URL_RE = /^https?:\/\/[^\s/$.?#][^\s]*$/i;
export const isValidUrl = (v: string) => URL_RE.test(v.trim());
export const isBlank = (v: string) => v.trim().length === 0;
