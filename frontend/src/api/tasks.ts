import { api } from './client';

/** 백엔드 task.dto 와 맞춘다. */
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE' | 'SKIPPED';
export type DocumentStatus = 'NOT_READY' | 'READY' | 'SUBMITTED';
/** 발급일 기준 유효기간 판정 (서버 계산). NONE = 유효기간 없는 서류 */
export type DocumentValidity = 'NONE' | 'UNKNOWN' | 'OK' | 'EXPIRES_BEFORE_DUE' | 'EXPIRED';

export interface UserDocument {
  id: number;
  name: string;
  issuer: string | null;
  required: boolean;
  conditionLabel: string | null;
  status: DocumentStatus;
  issuedDate: string | null;
  validityDays: number | null;
  expiresOn: string | null;
  validity: DocumentValidity;
  /** 서버가 만든 한국어 안내 문구 */
  validityMessage: string | null;
}

export interface UserTask {
  id: number;
  /** 할 일의 원본 템플릿 id. 꿀팁·일본어 표현을 고를 때 쓴다 */
  taskTemplateId: number;
  title: string;
  description: string | null;
  status: TaskStatus;
  dueDate: string | null;
  daysLeft: number | null;
  overdue: boolean;
  dueRule: string | null;
  /** true = 공식 안내에 근거한 기한, false = 권장 일정 (구버전 응답엔 없을 수 있음) */
  dueRuleOfficial?: boolean;
  sourceUrl?: string | null;
  missingBaseDate: string | null;
  documents: UserDocument[];
}

export interface StageGroup {
  stageId: number;
  name: string;
  tasks: UserTask[];
}

export interface Timeline {
  userVisaId: number;
  totalCount: number;
  closedCount: number;
  stages: StageGroup[];
}

export function fetchTimeline(userVisaId: number) {
  return api.get<Timeline>(`/api/tasks?userVisaId=${userVisaId}`);
}

export function changeTaskStatus(taskId: number, status: TaskStatus) {
  return api.patch<UserTask>(`/api/tasks/${taskId}/status`, { status });
}
