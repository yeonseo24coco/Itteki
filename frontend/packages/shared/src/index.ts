export * from './api';
export * from './auth';
export * from './types';

import type { ApiClient } from './api';
import type { HealthResponse } from './types';

export const getHealth = (client: ApiClient) => client.get<HealthResponse>('/api/v1/health');
