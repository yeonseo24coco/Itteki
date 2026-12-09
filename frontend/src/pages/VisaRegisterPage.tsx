import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import { EMPTY_BASE_DATES, baseDateKeysOf, fetchVisaTypes, registerVisa, type BaseDates, type VisaType } from '../api/visas';
import BaseDatesFields from '../components/BaseDatesFields';
import { ChevronRight } from '../components/Icons';
import Mei from '../components/Mei';

export default function VisaRegisterPage() {
  const navigate = useNavigate();
  const [visaTypes, setVisaTypes] = useState<VisaType[] | null>(null);
  const [visaTypeId, setVisaTypeId] = useState<number | null>(null);
  const [baseDates, setBaseDates] = useState<BaseDates>(EMPTY_BASE_DATES);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    fetchVisaTypes()
      .then(setVisaTypes)
      .catch(() => setError('비자 종류를 불러오지 못했습니다.'));
  }, []);

  const selectedType = visaTypes?.find((t) => t.id === visaTypeId) ?? null;
  const dateKeys = selectedType ? baseDateKeysOf(selectedType.baseDateTypes) : [];

  function selectType(type: VisaType) {
    setVisaTypeId(type.id);
    // 쓰지 않는 칸의 값은 비운다
    const keep = new Set(baseDateKeysOf(type.baseDateTypes));
    setBaseDates((prev) => {
      const next = { ...EMPTY_BASE_DATES };
      for (const k of keep) next[k] = prev[k];
      return next;
    });
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (visaTypeId === null) {
      setError('비자 종류를 선택해 주세요.');
      return;
    }
    setError(null);
    setSubmitting(true);
    try {
      const visa = await registerVisa(visaTypeId, baseDates);
      navigate(`/timeline?visa=${visa.id}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '등록 중 오류가 발생했습니다.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="register-page">
      <div className="page-head">
        <div>
          <p className="eyebrow">비자 등록</p>
          <h1 className="page-title">어떤 비자를 준비하세요?</h1>
          <p className="page-sub">비자 종류와 아는 날짜만 입력하세요. 할 일과 필요 서류, 마감일이 자동으로 만들어져요.</p>
        </div>
        <Mei size={76} className="page-head-mei" />
      </div>

      <form className="form wide" onSubmit={handleSubmit}>
        <fieldset className="card">
          <legend className="card-legend">
            <span className="step-dot">1</span> 비자 종류
          </legend>
          {visaTypes === null && !error && <p className="loading">불러오는 중…</p>}
          <div className="choice-list">
            {visaTypes?.map((type) => (
              <label key={type.id} className={`choice ${visaTypeId === type.id ? 'selected' : ''}`}>
                <input
                  type="radio"
                  name="visaType"
                  checked={visaTypeId === type.id}
                  onChange={() => selectType(type)}
                />
                <span className="choice-text">
                  <small>{type.countryName}</small>
                  <strong>{type.name}</strong>
                  {type.description && <span className="choice-desc">{type.description}</span>}
                </span>
                <span className="choice-mark" aria-hidden="true" />
              </label>
            ))}
          </div>
        </fieldset>

        <fieldset className="card">
          <legend className="card-legend">
            <span className="step-dot">2</span> 기준일 <span className="legend-note">나중에 수정할 수 있어요</span>
          </legend>
          {!selectedType ? (
            <p className="muted">비자 종류를 고르면 필요한 날짜를 알려 드려요</p>
          ) : dateKeys.length === 0 ? (
            <p className="muted">이 비자는 날짜 입력이 필요 없어요</p>
          ) : (
            <BaseDatesFields value={baseDates} onChange={setBaseDates} fields={dateKeys} />
          )}
        </fieldset>

        {error && <p className="error">{error}</p>}
        <div className="cta-stack">
          <span className="bubble">모르는 날짜는 비워 둬도 돼요</span>
          <button type="submit" className="btn btn-block" disabled={submitting}>
            <span>{submitting ? '등록 중…' : '등록하고 할 일 만들기'}</span>
            <ChevronRight />
          </button>
        </div>
      </form>
    </section>
  );
}
