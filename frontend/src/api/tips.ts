import { api } from './client';

/** 할 일(템플릿)별 메이의 꿀팁 */
export interface Tip {
  id: number;
  taskTemplateId: number;
  title: string;
  content: string;
}

export function fetchTips(taskTemplateIds: number[]) {
  if (taskTemplateIds.length === 0) return Promise.resolve([] as Tip[]);
  return api.get<Tip[]>(`/api/tips?taskTemplateIds=${taskTemplateIds.join(',')}`);
}
