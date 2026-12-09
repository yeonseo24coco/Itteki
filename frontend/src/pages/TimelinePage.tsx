import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router';
import { ApiError } from '../api/client';
import { fetchPhrases } from '../api/phrases';
import { fetchProfile, isProfileIncomplete } from '../api/profile';
import { changeTaskStatus, fetchTimeline, type TaskStatus, type Timeline, type UserTask } from '../api/tasks';
import { fetchTips, type Tip } from '../api/tips';
import { BASE_DATE_LABELS, baseDateKeysOf, fetchMyVisas, updateBaseDates, type BaseDates, type UserVisa } from '../api/visas';
import BaseDatesFields from '../components/BaseDatesFields';
import { ChevronRight, PlusIcon, UserIcon } from '../components/Icons';
import Mei from '../components/Mei';
import TaskCard from '../components/TaskCard';

/** createdAt(ISO) → 2026.12.03 */
function formatDate(iso: string) {
  return iso.slice(0, 10).replace(/-/g, '.');
}

/**
 * 같은 이름의 비자가 여럿이면 등록 순서대로 번호를 붙인다 ("워킹홀리데이 2").
 * 모바일 폭에서도 잘리지 않게 짧게 유지하고, 등록일은 select 아래 보조 줄에 보여 준다.
 */
function visaOptionLabel(v: UserVisa, all: UserVisa[]) {
  const same = all.filter((o) => o.visaTypeName === v.visaTypeName).sort((a, b) => a.id - b.id);
  return same.length > 1 ? `${v.visaTypeName} ${same.indexOf(v) + 1}` : v.visaTypeName;
}

export default function TimelinePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [visas, setVisas] = useState<UserVisa[] | null>(null);
  const [timeline, setTimeline] = useState<Timeline | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busyTaskId, setBusyTaskId] = useState<number | null>(null);
  const [editingDates, setEditingDates] = useState<BaseDates | null>(null);
  const [profileIncomplete, setProfileIncomplete] = useState(false);
  const [tipsByTemplate, setTipsByTemplate] = useState<Map<number, Tip[]>>(() => new Map());
  const [phraseCounts, setPhraseCounts] = useState<Map<number, number>>(() => new Map());
  const location = useLocation();
  /** 같은 이동(location.key + hash)에 대해 한 번만 스크롤한다. 상태 변경 후 재조회 때는 다시 스크롤하지 않음 */
  const scrolledFor = useRef<string | null>(null);

  // 1. 내 비자 목록
  useEffect(() => {
    fetchMyVisas()
      .then(setVisas)
      .catch(() => setError('비자 목록을 불러오지 못했습니다.'));
    // 프로필이 비어 있으면 안내 배너. 실패해도 타임라인은 그대로 보여 준다
    fetchProfile()
      .then((p) => setProfileIncomplete(!p || isProfileIncomplete(p)))
      .catch(() => setProfileIncomplete(false));
  }, []);

  // 2. 선택한 비자 (쿼리스트링 ?visa=, 없으면 가장 최근 등록)
  const selectedId = Number(searchParams.get('visa')) || visas?.[0]?.id;
  const selected = visas?.find((v) => v.id === selectedId) ?? null;

  const loadTimeline = useCallback((userVisaId: number) => {
    return fetchTimeline(userVisaId)
      .then(setTimeline)
      .catch((err) => setError(err instanceof ApiError ? err.message : '할 일을 불러오지 못했습니다.'));
  }, []);

  useEffect(() => {
    if (selected) loadTimeline(selected.id);
  }, [selected, loadTimeline]);

  // 3. 이 비자의 할 일 템플릿들로 꿀팁·일본어 표현을 한 번씩만 조회 (할 일마다 부르지 않는다)
  //    상태 변경 후 재조회해도 템플릿 구성이 같으면 다시 부르지 않도록 문자열 키로 비교
  const templateKey = useMemo(() => {
    if (!timeline) return '';
    const ids = new Set(timeline.stages.flatMap((s) => s.tasks.map((t) => t.taskTemplateId)));
    return [...ids].filter((id) => typeof id === 'number').sort((a, b) => a - b).join(',');
  }, [timeline]);

  useEffect(() => {
    if (!templateKey) return;
    const ids = templateKey.split(',').map(Number);
    let cancelled = false;
    // 부가 정보라 실패해도 타임라인은 그대로 둔다
    fetchTips(ids)
      .then((tips) => {
        if (cancelled) return;
        const map = new Map<number, Tip[]>();
        for (const tip of tips) map.set(tip.taskTemplateId, [...(map.get(tip.taskTemplateId) ?? []), tip]);
        setTipsByTemplate(map);
      })
      .catch(() => !cancelled && setTipsByTemplate(new Map()));
    fetchPhrases({ kind: 'templates', taskTemplateIds: ids })
      .then((phrases) => {
        if (cancelled) return;
        const map = new Map<number, number>();
        for (const p of phrases) {
          if (p.taskTemplateId !== null) map.set(p.taskTemplateId, (map.get(p.taskTemplateId) ?? 0) + 1);
        }
        setPhraseCounts(map);
      })
      .catch(() => !cancelled && setPhraseCounts(new Map()));
    return () => {
      cancelled = true;
    };
  }, [templateKey]);

  // 알림에서 넘어온 #task-{id} 로 스크롤하고 잠깐 하이라이트
  useEffect(() => {
    const hash = location.hash;
    if (!timeline || !hash) return;
    const marker = `${location.key}${hash}`;
    if (scrolledFor.current === marker) return;
    const el = document.getElementById(decodeURIComponent(hash.slice(1)));
    if (!el) return; // 다른 비자의 타임라인이 아직 보이는 중일 수 있다 → 다음 로드 때 다시 시도
    scrolledFor.current = marker;
    el.scrollIntoView({ behavior: 'smooth', block: 'center' });
    el.classList.remove('flash');
    void el.offsetWidth; // 애니메이션 재시작
    el.classList.add('flash');
    el.addEventListener('animationend', () => el.classList.remove('flash'), { once: true });
  }, [timeline, location.hash, location.key]);

  const selectedVisaId = selected?.id;
  const reloadTimeline = useCallback(async () => {
    if (selectedVisaId !== undefined) await loadTimeline(selectedVisaId);
  }, [selectedVisaId, loadTimeline]);

  async function handleStatus(task: UserTask, status: TaskStatus) {
    setBusyTaskId(task.id);
    try {
      await changeTaskStatus(task.id, status);
      if (selected) loadTimeline(selected.id);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '상태를 바꾸지 못했습니다.');
    } finally {
      setBusyTaskId(null);
    }
  }

  async function handleSaveDates() {
    if (!selected || !editingDates) return;
    setError(null);
    try {
      const updated = await updateBaseDates(selected.id, editingDates);
      setVisas((prev) => prev?.map((v) => (v.id === updated.id ? updated : v)) ?? null);
      setEditingDates(null);
      loadTimeline(updated.id); // 서버가 미완료 할 일의 기한을 다시 계산했다
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '기준일을 저장하지 못했습니다.');
    }
  }

  const dateKeys = selected ? baseDateKeysOf(selected.baseDateTypes) : [];

  if (visas === null) return error ? <p className="error">{error}</p> : <p className="loading">불러오는 중…</p>;

  if (visas.length === 0) {
    return (
      <section className="card empty-state">
        <Mei mood="sleepy" size={128} />
        <h1 className="card-title">아직 등록한 비자가 없어요</h1>
        <p className="card-sub">비자를 등록하면 할 일과 서류, 마감일이 단계별로 정리돼요.</p>
        <Link to="/visas/new" className="btn">
          <span>비자 등록하기</span>
          <ChevronRight />
        </Link>
      </section>
    );
  }

  const percent = timeline && timeline.totalCount > 0 ? Math.round((timeline.closedCount / timeline.totalCount) * 100) : 0;
  const hasOverdue = Boolean(
    timeline?.stages.some((s) => s.tasks.some((t) => t.overdue && t.status !== 'DONE' && t.status !== 'SKIPPED')),
  );
  const allDone = Boolean(timeline && timeline.totalCount > 0 && timeline.closedCount === timeline.totalCount);
  const mood = hasOverdue ? 'worried' : allDone ? 'cheer' : 'happy';

  return (
    <section className="timeline-page">
      <div className="page-head">
        <div>
          <p className="eyebrow">내 준비 타임라인</p>
          <h1 className="page-title">단계별로 하나씩 챙겨요</h1>
        </div>
        <Link to="/visas/new" className="btn btn-secondary btn-sm">
          <PlusIcon size={18} />
          <span>비자 추가</span>
        </Link>
      </div>

      <div className="card summary-card">
        <div className="summary-top">
          <div className="summary-info">
            {visas.length > 1 ? (
              <label className="visa-select">
                <span className="sr-only">타임라인을 볼 비자</span>
                <select
                  value={selected?.id}
                  onChange={(e) => {
                    setTimeline(null);
                    setEditingDates(null);
                    setSearchParams({ visa: e.target.value });
                  }}
                >
                  {visas.map((v) => (
                    <option key={v.id} value={v.id}>
                      {visaOptionLabel(v, visas)}
                    </option>
                  ))}
                </select>
                {selected && (
                  <span className="visa-select-sub">
                    {selected.countryName} · {formatDate(selected.createdAt)} 등록
                  </span>
                )}
              </label>
            ) : (
              <h2 className="summary-title">
                {selected?.countryName} {selected?.visaTypeName}
              </h2>
            )}
            <div className="summary-meta">
              {selected?.statusLabel && <span className="status-pill">{selected.statusLabel}</span>}
              <span className="summary-office">
                관할 공관 <strong>{selected?.officeName ?? '미정'}</strong>
              </span>
            </div>
          </div>
          <Mei
            mood={mood}
            size={88}
            className="summary-mei"
            label={hasOverdue ? '마감이 지난 할 일이 있어요' : allDone ? '모든 할 일을 마쳤어요' : undefined}
          />
        </div>

        {timeline && (
          <div className="summary-progress">
            <div className="progress-meta">
              <span>진행률</span>
              <span>
                <strong>{percent}%</strong> · {timeline.closedCount}/{timeline.totalCount} 완료
              </span>
            </div>
            <div
              className="progress"
              role="progressbar"
              aria-valuenow={percent}
              aria-valuemin={0}
              aria-valuemax={100}
              aria-label="진행률"
            >
              <div className="progress-bar" style={{ width: `${percent}%` }} />
            </div>
            <p className="rule-legend">
              ‘공식 기한’은 공식 안내에 근거한 기한, ‘권장 일정’은 준비를 돕는 일정이에요. 최신 내용은 출처 링크에서 확인하세요.
            </p>
            {hasOverdue && <p className="summary-alert">마감이 지난 할 일이 있어요. 아래에서 빨간 뱃지를 확인해 주세요.</p>}
          </div>
        )}

        {selected && dateKeys.length > 0 && (
          <div className="dates">
            {editingDates ? (
              <>
                <BaseDatesFields value={editingDates} onChange={setEditingDates} fields={dateKeys} />
                <div className="row">
                  <button type="button" className="btn" onClick={handleSaveDates}>
                    <span>저장하고 기한 다시 계산</span>
                  </button>
                  <button type="button" className="text-btn" onClick={() => setEditingDates(null)}>
                    취소
                  </button>
                </div>
              </>
            ) : (
              <div className="date-chips">
                <span className="date-chips-label">기준일</span>
                {dateKeys.map((key) => (
                  <span key={key} className={`chip ${selected.baseDates[key] ? '' : 'empty'}`}>
                    <span className="chip-key">{BASE_DATE_LABELS[key]}</span> {selected.baseDates[key] ?? '미정'}
                  </span>
                ))}
                <button type="button" className="chip chip-edit" onClick={() => setEditingDates(selected.baseDates)}>
                  수정
                </button>
              </div>
            )}
          </div>
        )}
      </div>

      {profileIncomplete && (
        <Link to="/profile" className="banner">
          <span className="menu-icon">
            <UserIcon size={20} />
          </span>
          <span className="banner-text">
            <small>내 정보 입력</small>
            <strong>거주지·병역 상태를 입력하면 나에게 맞는 서류와 관할 공관이 정해져요</strong>
          </span>
          <ChevronRight />
        </Link>
      )}

      {error && <p className="error">{error}</p>}

      {timeline && (
        <ol className="stages">
          {timeline.stages.map((stage, i) => (
            <li key={stage.stageId} className="stage">
              <div className="stage-rail" aria-hidden="true">
                <span className="stage-num">{i + 1}</span>
              </div>
              <div className="stage-body">
              <h2 className="stage-title">{stage.name}</h2>
              <ul className="tasks">
                {stage.tasks.map((task) => (
                  <TaskCard
                    key={task.id}
                    task={task}
                    onChangeStatus={handleStatus}
                    busy={busyTaskId === task.id}
                    onDocumentsChanged={reloadTimeline}
                    tips={tipsByTemplate.get(task.taskTemplateId)}
                    phraseCount={phraseCounts.get(task.taskTemplateId) ?? 0}
                  />
                ))}
              </ul>
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
