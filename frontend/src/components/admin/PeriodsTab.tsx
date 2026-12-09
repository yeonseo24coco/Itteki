import { useCallback, useEffect, useState } from 'react';
import {
  createPeriod,
  deletePeriod,
  fetchPeriods,
  updatePeriod,
  type ApplicationPeriod,
  type PeriodInput,
} from '../../api/admin';
import { PlusIcon } from '../Icons';
import { Field, FormDialog, adminErrorMessage } from './AdminUi';

function PeriodDialog({
  visaTypeId,
  period,
  onClose,
  onSaved,
}: {
  visaTypeId: number;
  period?: ApplicationPeriod;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [year, setYear] = useState(String(period?.applicationYear ?? new Date().getFullYear()));
  const [round, setRound] = useState(String(period?.roundNo ?? 1));
  const [start, setStart] = useState(period?.startDate ?? '');
  const [end, setEnd] = useState(period?.endDate ?? '');
  const [note, setNote] = useState(period?.note ?? '');

  const dirty = period
    ? year !== String(period.applicationYear) || round !== String(period.roundNo) || start !== period.startDate || end !== period.endDate || note !== (period.note ?? '')
    : Boolean(start || end || note);
  const endBefore = Boolean(start && end && end < start);
  const invalid = !start || !end || endBefore || !Number.isInteger(Number(year)) || Number(year) < 2000 || !Number.isInteger(Number(round)) || Number(round) < 1;

  return (
    <FormDialog
      title={period ? '접수 기간 수정' : '접수 기간 추가'}
      onClose={onClose}
      dirty={dirty}
      invalid={invalid}
      conflictMessage="같은 연도·회차의 접수 기간이 이미 있어요."
      onSubmit={async () => {
        const input: PeriodInput = {
          applicationYear: Number(year),
          roundNo: Number(round),
          startDate: start,
          endDate: end,
          ...(note.trim() ? { note: note.trim() } : {}),
        };
        if (period) await updatePeriod(period.id, input);
        else await createPeriod(visaTypeId, input);
        onSaved();
      }}
    >
      <div className="admin-grid-2">
        <Field label="접수 연도 *">
          <input type="number" value={year} required onChange={(e) => setYear(e.target.value)} />
        </Field>
        <Field label="회차 *">
          <input type="number" min={1} value={round} required onChange={(e) => setRound(e.target.value)} />
        </Field>
        <Field label="시작일 *">
          <input type="date" value={start} required onChange={(e) => setStart(e.target.value)} />
        </Field>
        <Field label="종료일 *">
          <input type="date" value={end} required onChange={(e) => setEnd(e.target.value)} />
        </Field>
      </div>
      {endBefore && <p className="admin-field-error">종료일은 시작일 이후여야 해요.</p>}
      <Field label="비고">
        <input value={note} maxLength={200} onChange={(e) => setNote(e.target.value)} />
      </Field>
    </FormDialog>
  );
}

export default function PeriodsTab({ visaTypeId, setNotice }: { visaTypeId: number; setNotice: (m: string | null) => void }) {
  const [items, setItems] = useState<ApplicationPeriod[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [dialog, setDialog] = useState<{ period?: ApplicationPeriod } | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setError(null);
    try {
      const list = await fetchPeriods(visaTypeId);
      setItems([...list].sort((a, b) => b.applicationYear - a.applicationYear || b.roundNo - a.roundNo));
    } catch (err) {
      setItems((prev) => prev ?? []);
      setError(adminErrorMessage(err, '접수 기간을 불러오지 못했어요.'));
    }
  }, [visaTypeId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function remove(p: ApplicationPeriod) {
    if (!window.confirm(`${p.applicationYear}년 ${p.roundNo}차 접수 기간을 삭제할까요?`)) return;
    setBusyId(p.id);
    setError(null);
    try {
      await deletePeriod(p.id);
      setNotice('삭제했어요.');
      await load();
    } catch (err) {
      setError(adminErrorMessage(err, '삭제하지 못했어요.'));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <section className="admin-panel flush" aria-label="접수 기간">
      <div className="admin-panel-head pad">
        <p className="admin-muted">비자 신청 접수 일정이에요. 사용자 타임라인의 접수 안내에 쓰여요.</p>
        <button type="button" className="btn btn-sm" onClick={() => setDialog({})}>
          <PlusIcon size={18} />
          <span>접수 기간 추가</span>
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
              <th scope="col">연도</th>
              <th scope="col" className="num">
                회차
              </th>
              <th scope="col">시작일</th>
              <th scope="col">종료일</th>
              <th scope="col">비고</th>
              <th scope="col">
                <span className="sr-only">작업</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {items === null ? (
              <tr>
                <td colSpan={6} className="admin-empty-cell">
                  불러오는 중…
                </td>
              </tr>
            ) : items.length === 0 ? (
              <tr>
                <td colSpan={6} className="admin-empty-cell">
                  등록된 접수 기간이 없어요.
                </td>
              </tr>
            ) : (
              items.map((p) => (
                <tr key={p.id}>
                  <th scope="row">{p.applicationYear}</th>
                  <td className="num">{p.roundNo}</td>
                  <td className="nowrap">{p.startDate}</td>
                  <td className="nowrap">{p.endDate}</td>
                  <td>{p.note ?? '-'}</td>
                  <td className="nowrap actions">
                    <button type="button" className="text-btn" onClick={() => setDialog({ period: p })}>
                      수정
                    </button>
                    <button type="button" className="text-btn danger" disabled={busyId === p.id} onClick={() => void remove(p)}>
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
        <PeriodDialog
          visaTypeId={visaTypeId}
          period={dialog.period}
          onClose={() => setDialog(null)}
          onSaved={() => {
            setNotice('저장했어요.');
            void load();
          }}
        />
      )}
    </section>
  );
}
