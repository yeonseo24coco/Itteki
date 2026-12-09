import { api } from './client';
import type { PostStatus, ReportTargetType } from './community';

/** 신고 처리 상태. PENDING = 대기 중, ACCEPTED = 숨김 확정, REJECTED = 문제없음(복구) */
export type ReportStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';
export type ResolveAction = 'HIDE' | 'RESTORE';

export interface ReportedTarget {
  targetType: ReportTargetType;
  targetId: number;
  /** 댓글이면 그 댓글이 달린 글 id */
  postId: number;
  /** 댓글이면 null 일 수 있다 */
  title: string | null;
  content: string | null;
  authorNickname: string;
  reportCount: number;
  /** 사유 code → 건수 */
  reasons: Record<string, number>;
  details: string[];
  latestReportedAt: string;
  targetStatus: PostStatus;
  aiSummary: string | null;
}

export interface ReportedTargetPage {
  items: ReportedTarget[];
  hasNext: boolean;
}

export const fetchAdminReports = (status: ReportStatus, page = 0, size = 20) =>
  api.get<ReportedTargetPage>(`/api/admin/reports?status=${status}&page=${page}&size=${size}`);

export const resolveReport = (targetType: ReportTargetType, targetId: number, action: ResolveAction) =>
  api.post<unknown>('/api/admin/reports/resolve', { targetType, targetId, action });

/** GET /api/admin/dashboard */
export interface AdminDashboard {
  users: { total: number; todaySignups: number; withdrawn: number };
  visas: { total: number; byType: { name: string; count: number }[] };
  reports: { pendingTargets: number; autoHiddenTargets: number };
  ai: {
    /** 집계 기준일 (yyyy-MM-dd) */
    date: string;
    calls: number;
    successCalls: number;
    /** 사용자 요청이 아닌 시스템 호출 (신고 요약 등) */
    systemCalls: number;
    inputTokens: number;
    outputTokens: number;
    cacheReadTokens: number;
    cacheCreationTokens: number;
    estimatedCostUsd: number;
    byAgent: { agentType: string; calls: number }[];
  };
  generatedAt: string;
}

export const fetchAdminDashboard = () => api.get<AdminDashboard>('/api/admin/dashboard');

/* =========================================================
   데이터 관리 — 공식 문서 · 비자 규칙 · 공관 · 변경 이력
   ========================================================= */

const A = '/api/admin';

// --- 공식 문서 ---
export interface SourceSummary {
  id: number;
  title: string;
  url: string;
  publisher: string | null;
  /** null = 공통 */
  visaTypeId: number | null;
  visaTypeName: string | null;
  /** yyyy-MM-dd */
  retrievedOn: string;
  active: boolean;
  /** 개발용 샘플 문서 */
  sample: boolean;
  contentLength: number;
  updatedAt: string;
}
export interface SourceDetail extends SourceSummary {
  content: string;
}
export interface SourceInput {
  title: string;
  url: string;
  publisher?: string;
  visaTypeId?: number | null;
  content: string;
  retrievedOn: string;
}

export function fetchSources(params: { active?: boolean; q?: string }) {
  const sp = new URLSearchParams();
  if (params.active !== undefined) sp.set('active', String(params.active));
  if (params.q) sp.set('q', params.q);
  const qs = sp.toString();
  return api.get<SourceSummary[]>(`${A}/sources${qs ? `?${qs}` : ''}`);
}
export const fetchSource = (id: number) => api.get<SourceDetail>(`${A}/sources/${id}`);
export const createSource = (input: SourceInput) => api.post<SourceDetail>(`${A}/sources`, input);
export const updateSource = (id: number, input: SourceInput) => api.put<SourceDetail>(`${A}/sources/${id}`, input);
export const setSourceActive = (id: number, active: boolean) =>
  api.patch<SourceSummary>(`${A}/sources/${id}/active`, { active });

// --- 국가 · 비자 종류 ---
export interface AdminCountry {
  id: number;
  code: string;
  name: string;
}
export interface AdminVisaType {
  id: number;
  code: string;
  name: string;
  description: string | null;
  countryId: number;
  countryName: string;
  active: boolean;
  sortOrder: number;
  taskTemplateCount: number;
  userVisaCount: number;
}
export interface VisaTypeInput {
  countryId: number;
  code: string;
  name: string;
  description?: string;
  sortOrder: number;
}

export const fetchAdminCountries = () => api.get<AdminCountry[]>(`${A}/countries`);
export const fetchAdminVisaTypes = () => api.get<AdminVisaType[]>(`${A}/visa-types`);
export const createVisaType = (input: VisaTypeInput) => api.post<AdminVisaType>(`${A}/visa-types`, input);
export const updateVisaType = (id: number, input: VisaTypeInput) =>
  api.put<AdminVisaType>(`${A}/visa-types/${id}`, input);
export const setVisaTypeActive = (id: number, active: boolean) =>
  api.patch<AdminVisaType>(`${A}/visa-types/${id}/active`, { active });

// --- 단계 ---
export interface AdminStage {
  id: number;
  name: string;
  sortOrder: number;
  taskTemplateCount: number;
}
export interface StageInput {
  name: string;
  sortOrder: number;
}
export const fetchStages = (visaTypeId: number) => api.get<AdminStage[]>(`${A}/visa-types/${visaTypeId}/stages`);
export const createStage = (visaTypeId: number, input: StageInput) =>
  api.post<AdminStage>(`${A}/visa-types/${visaTypeId}/stages`, input);
export const updateStage = (id: number, input: StageInput) => api.put<AdminStage>(`${A}/stages/${id}`, input);
export const deleteStage = (id: number) => api.delete<void>(`${A}/stages/${id}`);

// --- 할 일 · 서류 템플릿 ---
export type BaseDateType = 'DEPARTURE' | 'ENTRY' | 'MOVE_IN' | 'START_DATE' | 'RESIDENCE_EXPIRY';
export type ApplicantCondition = 'ALL' | 'MILITARY_NOT_COMPLETED';

export const BASE_DATE_TYPE_LABELS: Record<BaseDateType, string> = {
  DEPARTURE: '출국일',
  ENTRY: '입국일',
  MOVE_IN: '전입일',
  START_DATE: '입사일',
  RESIDENCE_EXPIRY: '재류기간 만료일',
};
export const APPLICANT_CONDITION_LABELS: Record<ApplicantCondition, string> = {
  ALL: '모든 신청자',
  MILITARY_NOT_COMPLETED: '병역 미필자',
};

export interface DocumentTemplate {
  id: number;
  name: string;
  description: string | null;
  issuer: string | null;
  validityDays: number | null;
  formVersion: string | null;
  applicantCondition: ApplicantCondition;
  applicantConditionLabel: string;
  required: boolean;
  sortOrder: number;
  active: boolean;
}
export interface DocumentTemplateInput {
  name: string;
  description?: string;
  issuer?: string;
  validityDays?: number | null;
  formVersion?: string;
  applicantCondition: ApplicantCondition;
  required: boolean;
  sortOrder: number;
}
export interface TaskTemplate {
  id: number;
  stageId: number;
  stageName: string;
  title: string;
  description: string | null;
  baseDateType: BaseDateType | null;
  baseDateLabel: string | null;
  /** 음수 = 기준일 전, 양수 = 후 */
  offsetDays: number | null;
  dueRuleOfficial?: boolean;
  sourceUrl?: string | null;
  sortOrder: number;
  active: boolean;
  userTaskCount: number;
  documents: DocumentTemplate[];
}
export interface TaskTemplateInput {
  stageId: number;
  title: string;
  description?: string;
  baseDateType?: BaseDateType | null;
  offsetDays?: number | null;
  dueRuleOfficial: boolean;
  sourceUrl?: string | null;
  sortOrder: number;
}

export const fetchTaskTemplates = (visaTypeId: number) =>
  api.get<TaskTemplate[]>(`${A}/visa-types/${visaTypeId}/task-templates`);
export const createTaskTemplate = (visaTypeId: number, input: TaskTemplateInput) =>
  api.post<TaskTemplate>(`${A}/visa-types/${visaTypeId}/task-templates`, input);
export const updateTaskTemplate = (id: number, input: TaskTemplateInput) =>
  api.put<TaskTemplate>(`${A}/task-templates/${id}`, input);
export const setTaskTemplateActive = (id: number, active: boolean) =>
  api.patch<TaskTemplate>(`${A}/task-templates/${id}/active`, { active });

export const createDocumentTemplate = (taskTemplateId: number, input: DocumentTemplateInput) =>
  api.post<DocumentTemplate>(`${A}/task-templates/${taskTemplateId}/documents`, input);
export const updateDocumentTemplate = (id: number, input: DocumentTemplateInput) =>
  api.put<DocumentTemplate>(`${A}/documents/${id}`, input);
export const setDocumentTemplateActive = (id: number, active: boolean) =>
  api.patch<DocumentTemplate>(`${A}/documents/${id}/active`, { active });

// --- 기존 사용자 수동 반영 ---
export interface ApplyImpact {
  openTaskCount: number;
  affectedUserCount: number;
  closedTaskCount: number;
  dueDateChangeCount: number;
  documentsToAddCount: number;
  documentsToRemoveCount: number;
}
export interface ApplyResult {
  updatedTasks: number;
  addedDocuments: number;
  removedDocuments: number;
  skippedClosed: number;
}
export const fetchApplyImpact = (taskTemplateId: number) =>
  api.get<ApplyImpact>(`${A}/task-templates/${taskTemplateId}/impact`);
export const applyTaskTemplate = (taskTemplateId: number) =>
  api.post<ApplyResult>(`${A}/task-templates/${taskTemplateId}/apply`, { confirm: true });

// --- 접수 기간 ---
export interface ApplicationPeriod {
  id: number;
  applicationYear: number;
  roundNo: number;
  startDate: string;
  endDate: string;
  note: string | null;
}
export interface PeriodInput {
  applicationYear: number;
  roundNo: number;
  startDate: string;
  endDate: string;
  note?: string;
}
export const fetchPeriods = (visaTypeId: number) =>
  api.get<ApplicationPeriod[]>(`${A}/visa-types/${visaTypeId}/periods`);
export const createPeriod = (visaTypeId: number, input: PeriodInput) =>
  api.post<ApplicationPeriod>(`${A}/visa-types/${visaTypeId}/periods`, input);
export const updatePeriod = (id: number, input: PeriodInput) =>
  api.put<ApplicationPeriod>(`${A}/periods/${id}`, input);
export const deletePeriod = (id: number) => api.delete<void>(`${A}/periods/${id}`);

// --- 공관 ---
export interface AdminOffice {
  id: number;
  countryId: number;
  name: string;
  address: string | null;
  phone: string | null;
  websiteUrl: string | null;
  jurisdictions: { code: string; label: string }[];
}
export interface OfficeInput {
  countryId: number;
  name: string;
  address?: string;
  phone?: string;
  websiteUrl?: string;
  jurisdictions: string[];
}
export const fetchAdminOffices = () => api.get<AdminOffice[]>(`${A}/offices`);
export const createOffice = (input: OfficeInput) => api.post<AdminOffice>(`${A}/offices`, input);
export const updateOffice = (id: number, input: OfficeInput) => api.put<AdminOffice>(`${A}/offices/${id}`, input);

// --- 변경 이력 ---
export interface AuditLog {
  id: number;
  adminNickname: string;
  action: string;
  targetType: string;
  targetId: number | null;
  summary: string;
  createdAt: string;
}
export interface AuditLogPage {
  items: AuditLog[];
  hasNext: boolean;
}
export function fetchAuditLogs(params: { targetType?: string; page?: number; size?: number }) {
  const sp = new URLSearchParams();
  if (params.targetType) sp.set('targetType', params.targetType);
  sp.set('page', String(params.page ?? 0));
  sp.set('size', String(params.size ?? 30));
  return api.get<AuditLogPage>(`${A}/audit-logs?${sp.toString()}`);
}
