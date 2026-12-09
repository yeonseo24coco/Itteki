import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import {
  createSource,
  fetchAdminVisaTypes,
  fetchSource,
  updateSource,
  type AdminVisaType,
  type SourceInput,
} from '../../api/admin';
import { ApiError } from '../../api/client';
import { Field, adminErrorMessage, isBlank, isValidUrl } from '../../components/admin/AdminUi';
import { useLeaveGuard } from '../../components/CommunityParts';
import { ChevronRight } from '../../components/Icons';

interface Form {
  title: string;
  url: string;
  publisher: string;
  visaTypeId: string; // '' = 공통
  retrievedOn: string;
  content: string;
}

const today = () => new Date().toISOString().slice(0, 10);
const EMPTY: Form = { title: '', url: '', publisher: '', visaTypeId: '', retrievedOn: today(), content: '' };

export default function AdminSourceEditPage() {
  const { id: idParam } = useParams();
  const navigate = useNavigate();
  const isNew = idParam === undefined;
  const id = isNew ? null : Number(idParam);

  const [visaTypes, setVisaTypes] = useState<AdminVisaType[]>([]);
  const [original, setOriginal] = useState<Form | null>(isNew ? EMPTY : null);
  const [form, setForm] = useState<Form>(EMPTY);
  const [sample, setSample] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);

  useEffect(() => {
    fetchAdminVisaTypes()
      .then(setVisaTypes)
      .catch(() => undefined);
  }, []);

  useEffect(() => {
    if (id === null) return;
    if (!Number.isInteger(id)) {
      setLoadError('문서를 찾을 수 없어요.');
      return;
    }
    let cancelled = false;
    fetchSource(id)
      .then((s) => {
        if (cancelled) return;
        const f: Form = {
          title: s.title,
          url: s.url,
          publisher: s.publisher ?? '',
          visaTypeId: s.visaTypeId === null ? '' : String(s.visaTypeId),
          retrievedOn: s.retrievedOn,
          content: s.content,
        };
        setOriginal(f);
        setForm(f);
        setSample(s.sample);
      })
      .catch((err) =>
        !cancelled &&
        setLoadError(err instanceof ApiError && err.status === 404 ? '문서를 찾을 수 없어요.' : adminErrorMessage(err, '문서를 불러오지 못했어요.')),
      );
    return () => {
      cancelled = true;
    };
  }, [id]);

  const dirty = original !== null && !done && JSON.stringify(original) !== JSON.stringify(form);
  useLeaveGuard(dirty);

  const set = (patch: Partial<Form>) => setForm((f) => ({ ...f, ...patch }));
  const urlBad = !isBlank(form.url) && !isValidUrl(form.url);
  const invalid = isBlank(form.title) || isBlank(form.url) || urlBad || isBlank(form.content) || !form.retrievedOn;

  async function submit(e: FormEvent) {
    e.preventDefault();
    if (invalid || submitting) return;
    setSubmitting(true);
    setError(null);
    const input: SourceInput = {
      title: form.title.trim(),
      url: form.url.trim(),
      ...(form.publisher.trim() ? { publisher: form.publisher.trim() } : {}),
      visaTypeId: form.visaTypeId ? Number(form.visaTypeId) : null,
      content: form.content,
      retrievedOn: form.retrievedOn,
    };
    try {
      if (id === null) await createSource(input);
      else await updateSource(id, input);
      setDone(true);
      navigate('/admin/sources', { state: { notice: isNew ? '새 문서를 등록했어요.' : '저장했어요.' } });
    } catch (err) {
      setError(adminErrorMessage(err, '저장하지 못했어요. 잠시 후 다시 시도해 주세요.', '같은 URL의 문서가 이미 있어요.'));
      setSubmitting(false);
    }
  }

  if (loadError) {
    return (
      <div className="admin-page-wrap">
        <p className="error">{loadError}</p>
        <Link to="/admin/sources" className="text-btn">
          목록으로
        </Link>
      </div>
    );
  }
  if (original === null) return <p className="loading">불러오는 중…</p>;

  return (
    <div className="admin-page-wrap admin-narrow">
      <nav className="admin-crumbs" aria-label="경로">
        <Link to="/admin/sources">공식 문서</Link>
        <ChevronRight size={14} />
        <span>{isNew ? '새 문서' : '편집'}</span>
      </nav>
      <div className="admin-page-head">
        <h1 className="admin-page-title">{isNew ? '새 문서 등록' : '문서 편집'}</h1>
      </div>

      {sample && (
        <p className="admin-banner" role="status">
          개발용 샘플 문서예요. 공식 자료로 바꿔 저장해 주세요.
        </p>
      )}

      <form className="admin-panel form admin-form" onSubmit={submit}>
        <p className="admin-hint">이 본문이 AI 답변의 근거로 쓰여요. 공식 자료의 내용을 그대로 옮겨 주세요.</p>
        {error && (
          <p className="error small admin-form-error" role="alert">
            {error}
          </p>
        )}
        <Field label="제목 *">
          <input value={form.title} maxLength={200} required onChange={(e) => set({ title: e.target.value })} />
        </Field>
        <Field label="원문 URL *" hint={urlBad ? undefined : 'https://… 형식'}>
          <input type="url" value={form.url} required placeholder="https://" onChange={(e) => set({ url: e.target.value })} />
          {urlBad && <small className="admin-field-error">http:// 또는 https://로 시작하는 주소를 입력해 주세요.</small>}
        </Field>
        <div className="admin-grid-2">
          <Field label="발행 기관">
            <input value={form.publisher} maxLength={200} placeholder="예) 주한일본대사관" onChange={(e) => set({ publisher: e.target.value })} />
          </Field>
          <Field label="비자 종류">
            <select value={form.visaTypeId} onChange={(e) => set({ visaTypeId: e.target.value })}>
              <option value="">공통 (모든 비자)</option>
              {visaTypes.map((v) => (
                <option key={v.id} value={v.id}>
                  {v.countryName} · {v.name}
                </option>
              ))}
            </select>
          </Field>
          <Field label="확인일 *" hint="공식 자료를 확인한 날짜">
            <input type="date" value={form.retrievedOn} required onChange={(e) => set({ retrievedOn: e.target.value })} />
          </Field>
        </div>
        <div className="admin-field">
          <span className="admin-field-row">
            <label htmlFor="src-content">본문 *</label>
            <span className="char-count">{form.content.length.toLocaleString()}자</span>
          </span>
          <textarea
            id="src-content"
            className="admin-textarea tall"
            value={form.content}
            required
            onChange={(e) => set({ content: e.target.value })}
          />
        </div>
        <div className="admin-dialog-actions">
          <Link to="/admin/sources" className="btn btn-secondary btn-sm">
            취소
          </Link>
          <button type="submit" className="btn btn-sm" disabled={invalid || submitting || (!isNew && !dirty)}>
            {submitting ? '저장하는 중…' : '저장'}
          </button>
        </div>
      </form>
    </div>
  );
}
