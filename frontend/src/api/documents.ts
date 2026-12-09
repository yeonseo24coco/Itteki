import { api } from './client';
import type { DocumentStatus, UserDocument } from './tasks';

export interface DocumentUpdate {
  status: DocumentStatus;
  /** yyyy-MM-dd. 미래 날짜는 서버가 400으로 거절한다 */
  issuedDate: string | null;
}

export function updateDocument(documentId: number, update: DocumentUpdate) {
  return api.patch<UserDocument>(`/api/documents/${documentId}`, update);
}
