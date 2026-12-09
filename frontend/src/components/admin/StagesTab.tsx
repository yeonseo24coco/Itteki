import { useCallback, useEffect, useState } from 'react';
import { createStage, deleteStage, fetchStages, updateStage, type AdminStage } from '../../api/admin';
import { PlusIcon } from '../Icons';
import { Field, FormDialog, adminErrorMessage, isBlank } from './AdminUi';

function StageDialog({
  visaTypeId,
  stage,
  onClose,
  onSaved,
}: {
  visaTypeId: number;
  stage?: AdminStage;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [name, setName] = useState(stage?.name ?? '');
  const [sortOrder, setSortOrder] = useState(String(stage?.sortOrder ?? 0));
  const dirty = stage ? name !== stage.name || sortOrder !== String(stage.sortOrder) : !isBlank(name);
  const invalid = isBlank(name) || sortOrder === '' || !Number.isInteger(Number(sortOrder));

  return (
    <FormDialog
      title={stage ? '단계 수정' : '단계 추가'}
      onClose={onClose}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 이름의 단계가 이미 있어요."
      onSubmit={async () => {
        const input = { name: name.trim(), sortOrder: Number(sortOrder) };
        if (stage) await updateStage(stage.id, input);
        else await createStage(visaTypeId, input);
        onSaved();
      }}
    >
      <Field label="단계 이름 *">
        <input value={name} required maxLength={100} placeholder="예) 신청 준비" onChange={(e) => setName(e.target.value)} />
      </Field>
      <Field label="순서 *" hint="작을수록 앞 단계예요">
        <input type="number" value={sortOrder} required onChange={(e) => setSortOrder(e.target.value)} />
      </Field>
    </FormDialog>
  );
}

export default function StagesTab({ visaTypeId, setNotice }: { visaTypeId: number; setNotice: (m: string | null) => void }) {
  const [stages, setStages] = useState<AdminStage[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [dialog, setDialog] = useState<{ stage?: AdminStage } | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      setStages([...(await fetchStages(visaTypeId))].sort((a, b) => a.sortOrder - b.sortOrder));
    } catch (err) {
      setStages((prev) => prev ?? []);
      setError(adminErrorMessage(err, '단계를 불러오지 못했어요.'));
    }
  }, [visaTypeId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function remove(s: AdminStage) {
    if (!window.confirm(`"${s.name}" 단계를 삭제할까요? 삭제하면 되돌릴 수 없어요.`)) return;
    setBusyId(s.id);
    setError(null);
    try {
      await deleteStage(s.id);
      setNotice('단계를 삭제했어요.');
      await load();
    } catch (err) {
      setError(adminErrorMessage(err, '삭제하지 못했어요.', '이 단계에 할 일이 남아 있어 삭제할 수 없어요. 할 일을 다른 단계로 옮기거나 비활성화한 뒤 다시 시도해 주세요.'));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <section className="admin-panel flush" aria-label="단계">
      <div className="admin-panel-head pad">
        <p className="admin-muted">사용자 타임라인에 보이는 단계 순서예요.</p>
        <button type="button" className="btn btn-sm" onClick={() => setDialog({})}>
          <PlusIcon size={18} />
          <span>단계 추가</span>
        </button>
      </div>
      {error && (
        <p className="error admin-inline-error" role="alert">
          {error}
        </p>
      )}
      <div className="admin-table-scroll">
        <table className="admin-table">
          <thead>
            <tr>
              <th scope="col" className="num narrow">
                순서
              </th>
              <th scope="col">단계 이름</th>
              <th scope="col" className="num">
                할 일 템플릿
              </th>
              <th scope="col">
                <span className="sr-only">작업</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {stages === null ? (
              <tr>
                <td colSpan={4} className="admin-empty-cell">
                  불러오는 중…
                </td>
              </tr>
            ) : stages.length === 0 ? (
              <tr>
                <td colSpan={4} className="admin-empty-cell">
                  아직 단계가 없어요. 단계를 먼저 추가해 주세요.
                </td>
              </tr>
            ) : (
              stages.map((s) => (
                <tr key={s.id}>
                  <td className="num">{s.sortOrder}</td>
                  <th scope="row">{s.name}</th>
                  <td className="num">{s.taskTemplateCount}</td>
                  <td className="nowrap actions">
                    <button type="button" className="text-btn" onClick={() => setDialog({ stage: s })}>
                      수정
                    </button>
                    <button type="button" className="text-btn danger" disabled={busyId === s.id} onClick={() => void remove(s)}>
                      삭제
                    </button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {dialog && (
        <StageDialog
          visaTypeId={visaTypeId}
          stage={dialog.stage}
          onClose={() => setDialog(null)}
          onSaved={() => {
            setNotice('저장했어요. 신규 등록자에게 바로 적용돼요.');
            void load();
          }}
        />
      )}
    </section>
  );
}
