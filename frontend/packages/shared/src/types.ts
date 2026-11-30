// 백엔드 OpenAPI 스펙에서 생성된 타입의 별칭.
// 직접 수정하지 말고, 백엔드 DTO를 바꾼 뒤 아래 순서로 다시 생성한다.
//   1) backend:  ./gradlew openApiSpec
//   2) frontend: pnpm gen:api
import type { components } from './generated/schema';

type Schemas = components['schemas'];

export type UserResponse = Schemas['UserResponse'];
export type TokenResponse = Schemas['TokenResponse'];
export type SignupRequest = Schemas['SignupRequest'];
export type LoginRequest = Schemas['LoginRequest'];
export type HealthResponse = Schemas['HealthResponse'];
export type ErrorBody = Schemas['ErrorBody'];

export type { components, paths } from './generated/schema';
