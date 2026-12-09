import { useEffect, useState } from 'react';
import { ApiError } from '../api/client';
import { updateDocument, type DocumentUpdate } from '../api/documents';
import type { DocumentStatus, UserDocument } from '../api/tasks';

const STATUS_OPTIONS: { value: DocumentStatus; label: string }[] = [
  { value: 'NOT_READY', label: '미준비' },
  { value: 'READY', label: '준비 완료' },
  { value: 'SUBMITTED', label: '제출 완료' },
];

interface Props {
  documents: UserDocument[];
  /** 서류를 바꾼 뒤 타임라인을 다시 불러온다 */
  onChanged: () => Promise<void>;
}

export function countPrepared(documents: UserDocument[]) {
  return documents.filter((d) => d.status !== 'NOT_READY').length;
}

/**
 * 서버가 판정한 유효기간 상태를 보여 준다. 날짜 계산은 하지 않는다.
 * UNKNOWN(발급일 미입력) 안내는 '준비 완료'일 때만 — 미준비 서류에는 잡음이라서.
 */
function ValidityNote({ doc, status }: { doc: UserDocument; status: DocumentStatus }) {
  if (doc.validity === 'NONE' || !doc.validityMessage) return null;
  if (doc.validity === 'UNKNOWN' && status !== 'READY') return null;
  switch (doc.validity) {
    case 'EXPIRED':
      return <span className="badge danger">{doc.validityMessage}</span>;
    case 'EXPIRES_BEFORE_DUE':
      return <span className="badge warn">{doc.validityMessage}</span>;
    case 'UNKNOWN':
      return <span className="hint">{doc.validityMessage}</span>;
    case 'OK':
      return <small className="muted">{doc.validityMessage}</small>;
  }
}

function DocumentRow({ doc, onChanged }: { doc: UserDocument; onChanged: () => Promise<void> }) {
  // 요청 중에도 고른 값이 바로 보이도록 로컬 값을 두고, 서버 값이 바뀌면 다시 맞춘다
  const [status, setStatus] = useState(doc.status);
  const [issuedDate, setIssuedDate] = useState(doc.issuedDate);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setStatus(doc.status);
    setIssuedDate(doc.issuedDate);
  }, [doc.status, doc.issuedDate]);

  async function save(next: DocumentUpdate) {
    if (busy) return;
    setBusy(true);
    setError(null);
    setStatus(next.status);
    setIssuedDate(next.issuedDate);
    try {
      await updateDocument(doc.id, next);
      await onChanged();
    } catch (err) {
      setStatus(doc.status);
      setIssuedDate(doc.issuedDate);
      setError(err instanceof ApiError ? err.message : '서류 상태를 저장하지 못했습니다.');
    } finally {
      setBusy(false);
    }
  }

  const prepared = status !== 'NOT_READY';
  const showNote =
    doc.validity !== 'NONE' && Boolean(doc.validityMessage) && (doc.validity !== 'UNKNOWN' || status === 'READY');

  return (
    <li className={`doc ${prepared ? 'prepared' : ''}`}>
      <div className="doc-main">
        <span className="doc-name">
          {doc.name}
          {doc.conditionLabel && <span className="tag">{doc.conditionLabel}만</span>}
          {doc.issuer && <small className="doc-issuer">{doc.issuer}</small>}
        </span>
        <div className="segmented" role="radiogroup" aria-label={`${doc.name} 준비 상태`}>
          {STATUS_OPTIONS.map((o) => (
            <button
              key={o.value}
              type="button"
              role="radio"
              aria-checked={status === o.value}
              className={status === o.value ? `on ${o.value.toLowerCase()}` : ''}
              disabled={busy}
              onClick={() => status !== o.value && save({ status: o.value, issuedDate })}
            >
              {o.label}
            </button>
          ))}
        </div>
      </div>
      {(prepared || showNote || error) && (
        <div className="doc-sub">
          {prepared && (
            <label className="doc-date">
              <span className="muted">발급일</span>
              <input
                type="date"
                value={issuedDate ?? ''}
                onChange={(e) => {
                  const value = e.target.value || null;
                  if (value === issuedDate) return;
                  // 연도를 키보드로 치는 중(0002-…, 0202-…)에는 저장하지 않는다
                  if (value !== null && Number(value.slice(0, 4)) < 1900) {
                    setIssuedDate(value);
                    return;
                  }
                  save({ status, issuedDate: value });
                }}
              />
            </label>
          )}
          <ValidityNote doc={doc} status={status} />
          {error && <span className="error small">{error}</span>}
        </div>
      )}
    </li>
  );
}

export default function DocumentChecklist({ documents, onChanged }: Props) {
  return (
    <ul className="documents">
      {documents.map((doc) => (
        <DocumentRow key={doc.id} doc={doc} onChanged={onChanged} />
      ))}
    </ul>
  );
}
