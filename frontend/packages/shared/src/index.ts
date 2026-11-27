export * from './api';
export * from './auth';

import type { ApiClient } from './api';

export interface HealthResponse {
  status: string;
  serverTime: string;
}

export const getHealth = (client: ApiClient) => client.get<HealthResponse>('/api/v1/health');
