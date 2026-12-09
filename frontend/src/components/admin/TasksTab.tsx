import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  APPLICANT_CONDITION_LABELS,
  BASE_DATE_TYPE_LABELS,
  applyTaskTemplate,
  createDocumentTemplate,
  createTaskTemplate,
  fetchApplyImpact,
  fetchStages,
  fetchTaskTemplates,
  setDocumentTemplateActive,
  setTaskTemplateActive,
  updateDocumentTemplate,
  updateTaskTemplate,
  type AdminStage,
  type ApplicantCondition,
  type ApplyImpact,
  type BaseDateType,
  type DocumentTemplate,
  type DocumentTemplateInput,
  type TaskTemplate,
} from '../../api/admin';
import { PlusIcon } from '../Icons';
import { DueRuleBadge, SourceLink, safeUrl } from '../DueRuleBadge';
import { ActiveBadge, AdminDialog, Field, FormDialog, adminErrorMessage, isBlank } from './AdminUi';

/** 기한 규칙을 사람이 읽는 문장으로 */
export function ruleText(t: Pick<TaskTemplate, 'baseDateType' | 'baseDateLabel' | 'offsetDays'>) {
  if (!t.baseDateType || t.offsetDays === null) return '기한 없음';
  const label = t.baseDateLabel ?? BASE_DATE_TYPE_LABELS[t.baseDateType];
  if (t.offsetDays === 0) return `${label} 당일`;
  return `${label} ${Math.abs(t.offsetDays)}일 ${t.offsetDays < 0 ? '전' : '후'}`;
}

const NOT_APPLIED = '기존 사용자에겐 아직 반영되지 않았어요.';

/* ---------- 할 일 템플릿 폼 ---------- */
function TaskDialog({
  visaTypeId,
  stages,
  task,
  onClose,
  onSaved,
}: {
  visaTypeId: number;
  stages: AdminStage[];
  task?: TaskTemplate;
  onClose: () => void;
  onSaved: (saved: TaskTemplate) => void;
}) {
  const [stageId, setStageId] = useState(task ? String(task.stageId) : stages[0] ? String(stages[0].id) : '');
  const [title, setTitle] = useState(task?.title ?? '');
  const [description, setDescription] = useState(task?.description ?? '');
  const [baseType, setBaseType] = useState<BaseDateType | ''>(task?.baseDateType ?? '');
  const [direction, setDirection] = useState<'before' | 'after'>(task?.offsetDays != null && task.offsetDays > 0 ? 'after' : 'before');
  const [days, setDays] = useState(task?.offsetDays != null ? String(Math.abs(task.offsetDays)) : '');
  const [sortOrder, setSortOrder] = useState(String(task?.sortOrder ?? 0));
  const [official, setOfficial] = useState(task?.dueRuleOfficial ?? false);
  const [sourceUrl, setSourceUrl] = useState(task?.sourceUrl ?? '');

  const dirty = task
    ? official !== (task.dueRuleOfficial ?? false) ||
      sourceUrl !== (task.sourceUrl ?? '') ||
      stageId !== String(task.stageId) ||
      title !== task.title ||
      description !== (task.description ?? '') ||
      baseType !== (task.baseDateType ?? '') ||
      (baseType !== '' && (days !== String(Math.abs(task.offsetDays ?? 0)) || direction !== ((task.offsetDays ?? 0) > 0 ? 'after' : 'before'))) ||
      sortOrder !== String(task.sortOrder)
    : !isBlank(title) || !isBlank(description) || baseType !== '' || official || !isBlank(sourceUrl);
  const daysBad = baseType !== '' && (days === '' || !Number.isInteger(Number(days)) || Number(days) < 0);
  const urlBad = !isBlank(sourceUrl) && safeUrl(sourceUrl.trim()) === null;
  const officialNoRule = official && (baseType === '' || days === '' || daysBad);
  const invalid = urlBad || officialNoRule || !stageId || isBlank(title) || daysBad || sortOrder === '' || !Number.isInteger(Number(sortOrder));

  return (
    <FormDialog
      title={task ? '할 일 수정' : '할 일 추가'}
      wide
      onClose={onClose}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 제목의 할 일이 이미 있어요."
      onSubmit={async () => {
        const n = Number(days);
        const input = {
          stageId: Number(stageId),
          title: title.trim(),
          ...(description.trim() ? { description: description.trim() } : {}),
          // 기준일과 일수는 둘 다 있거나 둘 다 없어야 한다
          ...(baseType !== '' ? { baseDateType: baseType, offsetDays: direction === 'before' ? -n : n } : {}),
          dueRuleOfficial: official && baseType !== '',
          sourceUrl: sourceUrl.trim() || null,
          sortOrder: Number(sortOrder),
        };
        onSaved(task ? await updateTaskTemplate(task.id, input) : await createTaskTemplate(visaTypeId, input));
      }}
    >
      <Field label="단계 *">
        <select value={stageId} required onChange={(e) => setStageId(e.target.value)}>
          {stages.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>
      </Field>
      <Field label="제목 *">
        <input value={title} required maxLength={200} onChange={(e) => setTitle(e.target.value)} />
      </Field>
      <Field label="설명">
        <textarea className="admin-textarea" rows={3} value={description} maxLength={1000} onChange={(e) => setDescription(e.target.value)} />
      </Field>

      <fieldset className="admin-fieldset">
        <legend>마감 기한 규칙</legend>
        <div className="admin-grid-2">
          <Field label="기준일">
            <select value={baseType} onChange={(e) => setBaseType(e.target.value as BaseDateType | '')}>
              <option value="">기한 없음</option>
              {(Object.keys(BASE_DATE_TYPE_LABELS) as BaseDateType[]).map((k) => (
                <option key={k} value={k}>
                  {BASE_DATE_TYPE_LABELS[k]}
                </option>
              ))}
            </select>
          </Field>
          <Field label="일수">
            <input type="number" min={0} value={days} disabled={baseType === ''} placeholder="예) 90" onChange={(e) => setDays(e.target.value)} />
          </Field>
        </div>
        <div className="admin-radios" role="radiogroup" aria-label="기준일 전후">
          <label>
            <input type="radio" name="dir" checked={direction === 'before'} disabled={baseType === ''} onChange={() => setDirection('before')} />
            기준일 전
          </label>
          <label>
            <input type="radio" name="dir" checked={direction === 'after'} disabled={baseType === ''} onChange={() => setDirection('after')} />
            기준일 후
          </label>
          <span className="admin-rule-preview" aria-live="polite">
            →{' '}
            {baseType === ''
              ? '기한 없음'
              : days === '' || daysBad
                ? '일수를 입력해 주세요'
                : ruleText({ baseDateType: baseType, baseDateLabel: null, offsetDays: direction === 'before' ? -Number(days) : Number(days) })}
          </span>
          {baseType !== '' && !daysBad && days !== '' && <DueRuleBadge official={official} />}
        </div>
        <label className="admin-check">
          <input type="checkbox" checked={official} onChange={(e) => setOfficial(e.target.checked)} />
          <span>이 기한은 공식 안내에 근거해요</span>
        </label>
        <p className="admin-hint">근거가 없는 권장 일정이면 끄세요. 꺼 두면 사용자에게 "권장 일정"으로 보여요.</p>
        {officialNoRule && (
          <p className="admin-field-error" role="alert">
            기한 규칙이 있어야 해요. 기준일과 일수를 입력해 주세요.
          </p>
        )}
      </fieldset>

      <Field label="출처 URL" hint="공식 안내 페이지 주소 (http/https, 500자 이내)">
        <input type="url" inputMode="url" value={sourceUrl} maxLength={500} placeholder="https://" onChange={(e) => setSourceUrl(e.target.value)} />
        {urlBad && <small className="admin-field-error">http:// 또는 https:// 로 시작하는 주소를 입력해 주세요.</small>}
      </Field>

      <Field label="순서 *" hint="같은 단계 안에서 작을수록 먼저 보여요">
        <input type="number" value={sortOrder} required onChange={(e) => setSortOrder(e.target.value)} />
      </Field>
    </FormDialog>
  );
}

/* ---------- 서류 템플릿 폼 ---------- */
function DocumentDialog({
  taskTemplate,
  doc,
  onClose,
  onSaved,
  onToggle,
}: {
  taskTemplate: TaskTemplate;
  doc?: DocumentTemplate;
  onClose: () => void;
  onSaved: () => void;
  onToggle?: () => void;
}) {
  const [name, setName] = useState(doc?.name ?? '');
  const [description, setDescription] = useState(doc?.description ?? '');
  const [issuer, setIssuer] = useState(doc?.issuer ?? '');
  const [validity, setValidity] = useState(doc?.validityDays != null ? String(doc.validityDays) : '');
  const [formVersion, setFormVersion] = useState(doc?.formVersion ?? '');
  const [condition, setCondition] = useState<ApplicantCondition>(doc?.applicantCondition ?? 'ALL');
  const [required, setRequired] = useState(doc?.required ?? true);
  const [sortOrder, setSortOrder] = useState(String(doc?.sortOrder ?? 0));

  const dirty = doc
    ? name !== doc.name ||
      description !== (doc.description ?? '') ||
      issuer !== (doc.issuer ?? '') ||
      validity !== (doc.validityDays != null ? String(doc.validityDays) : '') ||
      formVersion !== (doc.formVersion ?? '') ||
      condition !== doc.applicantCondition ||
      required !== doc.required ||
      sortOrder !== String(doc.sortOrder)
    : !isBlank(name);
  const validityBad = validity !== '' && (!Number.isInteger(Number(validity)) || Number(validity) <= 0);
  const invalid = isBlank(name) || validityBad || sortOrder === '' || !Number.isInteger(Number(sortOrder));

  return (
    <FormDialog
      title={doc ? '서류 수정' : `서류 추가 — ${taskTemplate.title}`}
      wide
      onClose={onClose}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 이름의 서류가 이미 있어요."
      onSubmit={async () => {
        const input: DocumentTemplateInput = {
          name: name.trim(),
          ...(description.trim() ? { description: description.trim() } : {}),
          ...(issuer.trim() ? { issuer: issuer.trim() } : {}),
          ...(validity !== '' ? { validityDays: Number(validity) } : {}),
          ...(formVersion.trim() ? { formVersion: formVersion.trim() } : {}),
          applicantCondition: condition,
          required,
          sortOrder: Number(sortOrder),
        };
        if (doc) await updateDocumentTemplate(doc.id, input);
        else await createDocumentTemplate(taskTemplate.id, input);
        onSaved();
      }}
    >
      <Field label="서류 이름 *">
        <input value={name} required maxLength={200} onChange={(e) => setName(e.target.value)} />
      </Field>
      <Field label="설명">
        <textarea className="admin-textarea" rows={2} value={description} maxLength={500} onChange={(e) => setDescription(e.target.value)} />
      </Field>
      <div className="admin-grid-2">
        <Field label="발급처">
          <input value={issuer} maxLength={100} onChange={(e) => setIssuer(e.target.value)} />
        </Field>
        <Field label="양식 버전">
          <input value={formVersion} maxLength={50} onChange={(e) => setFormVersion(e.target.value)} />
        </Field>
        <Field label="유효기간(일)" hint="발급일로부터. 비우면 제한 없음">
          <input type="number" min={1} value={validity} onChange={(e) => setValidity(e.target.value)} />
          {validityBad && <small className="admin-field-error">1 이상의 정수를 입력해 주세요.</small>}
        </Field>
        <Field label="해당자 조건">
          <select value={condition} onChange={(e) => setCondition(e.target.value as ApplicantCondition)}>
            {(Object.keys(APPLICANT_CONDITION_LABELS) as ApplicantCondition[]).map((k) => (
              <option key={k} value={k}>
                {APPLICANT_CONDITION_LABELS[k]}
              </option>
            ))}
          </select>
        </Field>
        <Field label="순서 *">
          <input type="number" value={sortOrder} required onChange={(e) => setSortOrder(e.target.value)} />
        </Field>
      </div>
      <label className="admin-check">
        <input type="checkbox" checked={required} onChange={(e) => setRequired(e.target.checked)} />
        <span>필수 서류</span>
      </label>
      {doc && onToggle && (
        <p className="admin-dialog-extra">
          현재 {doc.active ? '활성' : '비활성'} 상태예요.{' '}
          <button type="button" className="text-btn" onClick={onToggle}>
            {doc.active ? '비활성화' : '활성화'}
          </button>
        </p>
      )}
    </FormDialog>
  );
}

/* ---------- 기존 사용자 수동 반영 ---------- */
function ApplyDialog({
  task,
  onClose,
  onApplied,
}: {
  task: TaskTemplate;
  onClose: () => void;
  onApplied: (message: string) => void;
}) {
  const [impact, setImpact] = useState<ApplyImpact | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [agreed, setAgreed] = useState(false);
  const [applying, setApplying] = useState(false);

  useEffect(() => {
    fetchApplyImpact(task.id)
      .then(setImpact)
      .catch((err) => setError(adminErrorMessage(err, '영향 범위를 불러오지 못했어요.')));
  }, [task.id]);

  const nothing = impact !== null && impact.dueDateChangeCount + impact.documentsToAddCount + impact.documentsToRemoveCount === 0;

  async function apply() {
    setApplying(true);
    setError(null);
    try {
      const r = await applyTaskTemplate(task.id);
      onApplied(
        `기존 사용자에게 반영했어요. 할 일 ${r.updatedTasks}개 갱신, 서류 ${r.addedDocuments}개 추가·${r.removedDocuments}개 정리, 완료한 할 일 ${r.skippedClosed}개는 그대로 두었어요.`,
      );
    } catch (err) {
      setError(adminErrorMessage(err, '반영하지 못했어요. 잠시 후 다시 시도해 주세요.'));
      setApplying(false);
    }
  }

  return (
    <AdminDialog title="기존 사용자에게 반영" onClose={onClose} canClose={() => !applying}>
      <div className="admin-apply">
        <p className="admin-apply-target">
          <strong>{task.title}</strong>
          <span className="admin-muted"> · {ruleText(task)}</span>
        </p>
        {error && (
          <p className="error small" role="alert">
            {error}
          </p>
        )}
        {!impact && !error && <p className="admin-muted">영향 범위를 계산하는 중…</p>}
        {impact && (
          <>
            <p className="admin-apply-sentence">
              미완료 할 일 <strong>{impact.openTaskCount}개</strong>(사용자 {impact.affectedUserCount}명)의 마감일{' '}
              <strong>{impact.dueDateChangeCount}개</strong>가 바뀌고 서류 <strong>{impact.documentsToAddCount}개</strong>가 추가돼요
              {impact.documentsToRemoveCount > 0 && (
                <>
                  , 서류 <strong>{impact.documentsToRemoveCount}개</strong>가 정리돼요
                </>
              )}
              . 완료한 할 일 {impact.closedTaskCount}개는 바뀌지 않아요.
            </p>
            <p className="admin-hint">제목·설명 수정은 이미 모든 사용자에게 보여요. 여기서는 마감일 규칙과 서류만 기존 할 일에 반영해요.</p>
            {nothing ? (
              <p className="admin-banner">반영할 변경이 없어요.</p>
            ) : (
              <label className="admin-check">
                <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />
                <span>위 내용을 확인했고, 기존 사용자에게 반영해요.</span>
              </label>
            )}
          </>
        )}
        <div className="admin-dialog-actions">
          <button type="button" className="btn btn-secondary btn-sm" disabled={applying} onClick={(e) => (e.currentTarget.closest('dialog') as HTMLDialogElement | null)?.close()}>
            닫기
          </button>
          <button
            type="button"
            className="btn btn-sm btn-caution"
            disabled={!impact || nothing || !agreed || applying}
            onClick={() => void apply()}
          >
            {applying ? '반영하는 중…' : '반영하기'}
          </button>
        </div>
      </div>
    </AdminDialog>
  );
}

/* ---------- 탭 본체 ---------- */
export default function TasksTab({ visaTypeId, setNotice }: { visaTypeId: number; setNotice: (m: string | null) => void }) {
  const [stages, setStages] = useState<AdminStage[] | null>(null);
  const [tasks, setTasks] = useState<TaskTemplate[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [taskDialog, setTaskDialog] = useState<{ task?: TaskTemplate } | null>(null);
  const [docDialog, setDocDialog] = useState<{ task: TaskTemplate; doc?: DocumentTemplate } | null>(null);
  const [applyFor, setApplyFor] = useState<TaskTemplate | null>(null);
  /** 저장 직후 "반영하시겠어요?" 안내 */
  const [pendingApply, setPendingApply] = useState<number | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [s, t] = await Promise.all([fetchStages(visaTypeId), fetchTaskTemplates(visaTypeId)]);
      setStages([...s].sort((a, b) => a.sortOrder - b.sortOrder));
      setTasks(t);
    } catch (err) {
      setStages((p) => p ?? []);
      setTasks((p) => p ?? []);
      setError(adminErrorMessage(err, '할 일 목록을 불러오지 못했어요.'));
    }
  }, [visaTypeId]);

  useEffect(() => {
    void load();
  }, [load]);

  const groups = useMemo(() => {
    if (!tasks || !stages) return [];
    const byStage = new Map<number, TaskTemplate[]>();
    for (const t of tasks) byStage.set(t.stageId, [...(byStage.get(t.stageId) ?? []), t]);
    const order = [...stages.map((s) => ({ id: s.id, name: s.name }))];
    for (const t of tasks) if (!order.some((o) => o.id === t.stageId)) order.push({ id: t.stageId, name: t.stageName });
    return order.map((o) => ({ ...o, items: (byStage.get(o.id) ?? []).sort((a, b) => a.sortOrder - b.sortOrder) }));
  }, [tasks, stages]);

  const taskById = (id: number) => tasks?.find((t) => t.id === id) ?? null;

  function saved(templateId: number, message: string) {
    setNotice(message);
    setPendingApply(templateId);
    void load();
  }

  async function toggleTask(t: TaskTemplate) {
    const next = !t.active;
    const msg = next
      ? `"${t.title}"을(를) 다시 활성화할까요? 신규 등록자에게 보여요.`
      : `"${t.title}"을(를) 비활성화할까요? 신규 등록자에게는 보이지 않아요. (기존 사용자의 할 일은 그대로예요)`;
    if (!window.confirm(msg)) return;
    setBusyId(`t${t.id}`);
    setError(null);
    try {
      await setTaskTemplateActive(t.id, next);
      saved(t.id, next ? '활성화했어요.' : '비활성화했어요.');
    } catch (err) {
      setError(adminErrorMessage(err, '상태를 바꾸지 못했어요.'));
    } finally {
      setBusyId(null);
    }
  }

  async function toggleDoc(task: TaskTemplate, d: DocumentTemplate) {
    const next = !d.active;
    if (!window.confirm(next ? `"${d.name}" 서류를 다시 활성화할까요?` : `"${d.name}" 서류를 비활성화할까요? 신규 등록자에게는 보이지 않아요.`)) return;
    setError(null);
    try {
      await setDocumentTemplateActive(d.id, next);
      setDocDialog(null);
      saved(task.id, next ? '서류를 활성화했어요.' : '서류를 비활성화했어요.');
    } catch (err) {
      setError(adminErrorMessage(err, '상태를 바꾸지 못했어요.'));
    }
  }

  const noStages = stages !== null && stages.length === 0;

  return (
    <section aria-label="할 일·서류">
      <div className="admin-panel-head">
        <p className="admin-muted">신규 등록자에게는 저장 즉시 적용돼요. 기존 사용자에게는 "기존 사용자에게 반영"을 눌러 수동으로 적용해요.</p>
        <button type="button" className="btn btn-sm" disabled={noStages || stages === null} onClick={() => setTaskDialog({})}>
          <PlusIcon size={18} />
          <span>할 일 추가</span>
        </button>
      </div>

      {pendingApply !== null && taskById(pendingApply) && (
        <div className="admin-banner with-action" role="status">
          <span>{NOT_APPLIED} 반영하시겠어요?</span>
          <span>
            <button type="button" className="btn btn-sm btn-caution" onClick={() => setApplyFor(taskById(pendingApply))}>
              지금 반영
            </button>
            <button type="button" className="text-btn" onClick={() => setPendingApply(null)}>
              나중에
            </button>
          </span>
        </div>
      )}
      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {noStages && <p className="admin-banner">단계가 없어요. "단계" 탭에서 단계를 먼저 추가해 주세요.</p>}
      {tasks === null && <p className="loading">불러오는 중…</p>}

      <div className="admin-groups">
        {groups.map((g) => (
          <div key={g.id} className="admin-group">
            <h3 className="admin-group-title">
              {g.name} <span className="admin-muted">{g.items.length}개</span>
            </h3>
            {g.items.length === 0 ? (
              <p className="admin-muted admin-group-empty">이 단계에는 아직 할 일이 없어요.</p>
            ) : (
              g.items.map((t) => (
                <article key={t.id} className={`admin-panel task-tpl ${t.active ? '' : 'inactive'}`}>
                  <div className="task-tpl-head">
                    <div>
                      <h4 className="task-tpl-title">
                        {t.title} <ActiveBadge active={t.active} />
                      </h4>
                      {t.description && <p className="task-tpl-desc">{t.description}</p>}
                      <p className="task-tpl-meta">
                        <span className="tag">{ruleText(t)}</span>
                        {t.baseDateType && t.offsetDays !== null && <DueRuleBadge official={t.dueRuleOfficial ?? false} />}
                        <SourceLink url={t.sourceUrl} />
                        <span className="admin-muted">진행 중인 사용자 할 일 {t.userTaskCount.toLocaleString()}개 · 순서 {t.sortOrder}</span>
                      </p>
                    </div>
                    <div className="task-tpl-actions">
                      <button type="button" className="btn btn-secondary btn-sm" onClick={() => setApplyFor(t)}>
                        기존 사용자에게 반영
                      </button>
                      <button type="button" className="text-btn" onClick={() => setTaskDialog({ task: t })}>
                        편집
                      </button>
                      <button type="button" className="text-btn" disabled={busyId === `t${t.id}`} onClick={() => void toggleTask(t)}>
                        {t.active ? '비활성화' : '활성화'}
                      </button>
                    </div>
                  </div>
                  <ul className="doc-chips" aria-label="서류">
                    {t.documents.map((d) => (
                      <li key={d.id}>
                        <button
                          type="button"
                          className={`doc-chip ${d.active ? '' : 'inactive'}`}
                          onClick={() => setDocDialog({ task: t, doc: d })}
                          title="서류 편집"
                        >
                          {d.name}
                          {d.required && <span className="doc-chip-req">필수</span>}
                          {d.applicantCondition !== 'ALL' && <span className="doc-chip-cond">{d.applicantConditionLabel}</span>}
                          {!d.active && <span className="doc-chip-cond">비활성</span>}
                        </button>
                      </li>
                    ))}
                    <li>
                      <button type="button" className="doc-chip add" onClick={() => setDocDialog({ task: t })}>
                        <PlusIcon size={14} /> 서류 추가
                      </button>
                    </li>
                  </ul>
                </article>
              ))
            )}
          </div>
        ))}
      </div>

      {taskDialog && stages && (
        <TaskDialog
          visaTypeId={visaTypeId}
          stages={stages}
          task={taskDialog.task}
          onClose={() => setTaskDialog(null)}
          onSaved={(s) => saved(s.id ?? taskDialog.task?.id ?? 0, `저장했어요. 신규 등록자에게는 바로 적용돼요. ${NOT_APPLIED}`)}
        />
      )}
      {docDialog && (
        <DocumentDialog
          taskTemplate={docDialog.task}
          doc={docDialog.doc}
          onClose={() => setDocDialog(null)}
          onSaved={() => saved(docDialog.task.id, `서류를 저장했어요. ${NOT_APPLIED}`)}
          onToggle={docDialog.doc ? () => void toggleDoc(docDialog.task, docDialog.doc as DocumentTemplate) : undefined}
        />
      )}
      {applyFor && (
        <ApplyDialog
          task={applyFor}
          onClose={() => setApplyFor(null)}
          onApplied={(m) => {
            setNotice(m);
            setApplyFor(null);
            setPendingApply(null);
            void load();
          }}
        />
      )}
    </section>
  );
}
