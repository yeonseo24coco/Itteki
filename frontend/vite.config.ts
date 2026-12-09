import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // 개발 중에는 /api 요청을 Spring Boot(8080)로 넘긴다. 같은 출처로 보이므로 CORS 설정이 필요 없다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  build: {
    // 운영 빌드 결과를 Spring Boot 정적 리소스로 내보내 jar 하나로 배포한다.
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
});
