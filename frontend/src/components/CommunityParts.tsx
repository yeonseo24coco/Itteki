import { useEffect, useId, useRef, useState, type FormEvent } from 'react';
import {
  COMMUNITY_LIMITS,
  createReport,
  errorMessage,
  fetchReportReasons,
  isAlreadyReported,
  type CodeLabel,
  type ReportTargetType,
} from '../api/community';
import { CharCounter } from './AiParts';

let reasonsCache: Promise<CodeLabel[]> | null = null;

/** 신고 사유 목록은 거의 바뀌지 않아 한 번만 불러온다 */
export function useReportReasons() {
  const [reasons, setReasons] = useState<CodeLabel[] | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let cancelled = false;
    reasonsCache ??= fetchReportReasons().catch((err) => {
      reasonsCache = null;
      throw err;
    });
    reasonsCache.then(
      (r) => !cancelled && setReasons(r),
      () => !cancelled && setFailed(true),
    );
    return () => {
      cancelled = true;
    };
  }, []);
  return { reasons, failed };
}

interface ReportDialogProps {
  targetType: ReportTargetType;
  targetId: number;
  onClose: () => void;
}

/** 신고 모달 — 사유 라디오 + 선택 상세 입력. 409면 "이미 신고했어요" */
export function ReportDialog({ targetType, targetId, onClose }: ReportDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const { reasons, failed } = useReportReasons();
  const [reason, setReason] = useState('');
  const [detail, setDetail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  /** null = 아직, 'done' = 접수됨, 'already' = 이미 신고함 */
  const [result, setResult] = useState<'done' | 'already' | null>(null);

  useEffect(() => {
    const dialog = ref.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  const tooLong = detail.length > COMMUNITY_LIMITS.reportDetail;
  const what = targetType === 'POST' ? '글' : '댓글';

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!reason || tooLong) return;
    setSubmitting(true);
    setError(null);
    try {
      const trimmed = detail.trim();
      await createReport({ targetType, targetId, reason, ...(trimmed ? { detail: trimmed } : {}) });
      setResult('done');
    } catch (err) {
      if (isAlreadyReported(err)) setResult('already');
      else setError(errorMessage(err, '신고하지 못했어요. 잠시 후 다시 시도해 주세요.'));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <dialog
      ref={ref}
      className="sheet"
      aria-labelledby={titleId}
      onClose={onClose}
      onClick={(e) => {
        // 바깥(backdrop) 클릭으로 닫기
        if (e.target === e.currentTarget) ref.current?.close();
      }}
    >
      {result ? (
        <div className="sheet-body">
          <h2 id={titleId} className="card-title">
            {result === 'done' ? '신고가 접수됐어요' : '이미 신고했어요'}
          </h2>
          <p className="card-sub">
            {result === 'done'
              ? '관리자가 확인한 뒤 처리할게요. 알려 주셔서 고마워요.'
              : `이 ${what}은(는) 이미 신고하셨어요. 관리자가 확인 중이에요.`}
          </p>
          <div className="sheet-actions">
            <button type="button" className="btn btn-sm" onClick={() => ref.current?.close()}>
              확인
            </button>
          </div>
        </div>
      ) : (
        <form className="sheet-body" onSubmit={submit}>
          <h2 id={titleId} className="card-title">
            {what} 신고하기
          </h2>
          <p className="card-sub">신고 사유를 골라 주세요. 신고한 사람은 공개되지 않아요.</p>

          <fieldset className="report-reasons">
            <legend className="sr-only">신고 사유</legend>
            {failed && <p className="error small">사유를 불러오지 못했어요.</p>}
            {!reasons && !failed && <p className="muted">불러오는 중…</p>}
            {reasons?.map((r) => (
              <label key={r.code} className={`report-reason ${reason === r.code ? 'on' : ''}`}>
                <input
                  type="radio"
                  name="report-reason"
                  value={r.code}
                  checked={reason === r.code}
                  onChange={() => setReason(r.code)}
                />
                <span>{r.label}</span>
              </label>
            ))}
          </fieldset>

          <label className="writing-label" htmlFor={`${titleId}-detail`}>
            <span>
              자세한 내용 <small className="muted">(선택)</small>
            </span>
            <CharCounter value={detail} max={COMMUNITY_LIMITS.reportDetail} />
          </label>
          <textarea
            id={`${titleId}-detail`}
            className="ai-textarea report-detail"
            value={detail}
            rows={3}
            placeholder="어떤 점이 문제인지 알려 주시면 확인에 도움이 돼요."
            onChange={(e) => setDetail(e.target.value)}
          />

          {error && (
            <p className="error small" role="alert">
              {error}
            </p>
          )}

          <div className="sheet-actions">
            <button type="button" className="btn btn-secondary btn-sm" onClick={() => ref.current?.close()}>
              취소
            </button>
            <button type="submit" className="btn btn-danger btn-sm" disabled={!reason || tooLong || submitting}>
              {submitting ? '신고하는 중…' : '신고하기'}
            </button>
          </div>
        </form>
      )}
    </dialog>
  );
}

/**
 * 저장하지 않은 변경이 있을 때 이탈 경고.
 * BrowserRouter라 useBlocker를 쓸 수 없어, 새로고침·닫기는 beforeunload로,
 * 앱 안 링크 클릭은 캡처 단계에서 확인 창을 띄워 막는다.
 */
export function useLeaveGuard(dirty: boolean, message = '작성 중인 내용이 사라져요. 나가시겠어요?') {
  useEffect(() => {
    if (!dirty) return;
    const onBeforeUnload = (e: BeforeUnloadEvent) => {
      e.preventDefault();
    };
    const onClick = (e: MouseEvent) => {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      const a = (e.target as Element | null)?.closest?.('a[href]');
      if (!a || a.getAttribute('target') === '_blank') return;
      if (!window.confirm(message)) {
        e.preventDefault();
        e.stopPropagation();
      }
    };
    window.addEventListener('beforeunload', onBeforeUnload);
    document.addEventListener('click', onClick, true);
    return () => {
      window.removeEventListener('beforeunload', onBeforeUnload);
      document.removeEventListener('click', onClick, true);
    };
  }, [dirty, message]);
}
