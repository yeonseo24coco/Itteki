import { Link } from 'react-router';
import type { TaskStatus, UserTask } from '../api/tasks';
import type { Tip } from '../api/tips';
import DocumentChecklist, { countPrepared } from './DocumentChecklist';
import { ChevronRight, PhraseIcon, SparkleIcon } from './Icons';
import Mei from './Mei';
import { DueRuleBadge, SourceLink } from './DueRuleBadge';

interface Props {
  task: UserTask;
  onChangeStatus: (task: UserTask, status: TaskStatus) => void;
  busy: boolean;
  /** 서류 상태/발급일을 바꾼 뒤 타임라인을 다시 불러온다 */
  onDocumentsChanged: () => Promise<void>;
  /** 이 할 일 템플릿의 꿀팁 (없으면 영역을 숨김) */
  tips?: Tip[];
  /** 이 할 일 상황에서 쓰는 일본어 표현 수 */
  phraseCount?: number;
}

/** 마감 뱃지: 지남 빨강, 7일 이내 노랑, 그 외 살구색, 완료 초록 (daysLeft는 서버 계산값) */
export function DueBadge({ task }: { task: UserTask }) {
  if (task.status === 'DONE') return <span className="badge done">완료</span>;
  if (task.status === 'SKIPPED') return <span className="badge muted-badge">건너뜀</span>;
  if (task.daysLeft === null) return null;
  if (task.overdue) return <span className="badge danger">{-task.daysLeft}일 지남</span>;
  if (task.daysLeft === 0) return <span className="badge warn">D-DAY</span>;
  return <span className={`badge ${task.daysLeft <= 7 ? 'warn' : ''}`}>D-{task.daysLeft}</span>;
}

export default function TaskCard({ task, onChangeStatus, busy, onDocumentsChanged, tips = [], phraseCount = 0 }: Props) {
  const closed = task.status === 'DONE' || task.status === 'SKIPPED';
  const prepared = countPrepared(task.documents);

  return (
    <li id={`task-${task.id}`} className={`task ${closed ? 'closed' : ''} ${task.overdue ? 'overdue' : ''}`}>
      <div className="task-top">
        <label className="task-check">
          <input
            type="checkbox"
            checked={task.status === 'DONE'}
            disabled={busy}
            onChange={(e) => onChangeStatus(task, e.target.checked ? 'DONE' : 'TODO')}
          />
          <span className="task-title">{task.title}</span>
        </label>
        <DueBadge task={task} />
      </div>
      <div className="task-meta">
        {task.dueDate && <span className="task-date">{task.dueDate}</span>}
        {task.dueRule && (
          <>
            <span className="muted">{task.dueRule}</span>
            <DueRuleBadge official={task.dueRuleOfficial ?? false} explain />
          </>
        )}
        <SourceLink url={task.sourceUrl} />
        {task.documents.length > 0 && (
          <span className={`doc-count ${prepared === task.documents.length ? 'complete' : ''}`}>
            서류 {prepared}/{task.documents.length} 준비
          </span>
        )}
      </div>
      {task.missingBaseDate && <p className="hint">{task.missingBaseDate}을(를) 입력하면 기한이 정해져요</p>}
      {task.description && <p className="task-desc">{task.description}</p>}
      {(tips.length > 0 || phraseCount > 0 || !closed) && (
        <div className="task-extras">
          {tips.length > 0 && (
            <details className="tip-box">
              <summary>
                <Mei mood="happy" size={28} />
                <span className="tip-summary-text">메이의 꿀팁{tips.length > 1 ? ` ${tips.length}개` : ''}</span>
                <span className="tip-chev" aria-hidden="true" />
              </summary>
              <ul className="tip-list">
                {tips.map((tip) => (
                  <li key={tip.id}>
                    <strong>{tip.title}</strong>
                    <p>{tip.content}</p>
                  </li>
                ))}
              </ul>
            </details>
          )}
          {phraseCount > 0 && (
            <Link to={`/phrases?template=${task.taskTemplateId}`} className="phrase-link">
              <PhraseIcon size={18} />
              <span>이 상황에서 쓰는 일본어 {phraseCount}개</span>
              <ChevronRight size={16} />
            </Link>
          )}
          {!closed && (
            <Link to={`/ai/qna?q=${encodeURIComponent(`'${task.title}' 할 일은 어떻게 준비하면 되나요?`)}`} className="phrase-link">
              <SparkleIcon size={18} />
              <span>메이에게 물어보기</span>
              <ChevronRight size={16} />
            </Link>
          )}
        </div>
      )}
      {task.documents.length > 0 && <DocumentChecklist documents={task.documents} onChanged={onDocumentsChanged} />}
      {(!closed || task.status === 'SKIPPED') && (
        <div className="task-actions">
          {!closed && (
            <button type="button" className="text-btn" disabled={busy} onClick={() => onChangeStatus(task, 'SKIPPED')}>
              해당 없음
            </button>
          )}
          {task.status === 'SKIPPED' && (
            <button type="button" className="text-btn" disabled={busy} onClick={() => onChangeStatus(task, 'TODO')}>
              되돌리기
            </button>
          )}
        </div>
      )}
    </li>
  );
}
