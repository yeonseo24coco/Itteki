package com.visamate.ai.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.visamate.ai.client.LlmClient;
import com.visamate.ai.client.LlmRequest;
import com.visamate.ai.client.LlmResponse;
import com.visamate.ai.client.LlmUnavailableException;
import com.visamate.ai.client.LlmUsage;
import com.visamate.ai.service.AiSystemQuota;
import com.visamate.ai.service.AiUsageService;
import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

/**
 * 모든 LLM 호출의 공통 흐름. 트랜잭션 밖에서 부른다 (LLM 응답을 기다리는 동안 DB 커넥션을 잡지 않도록).
 *
 * 1. 일일 한도 확인 + 호출 예약 (AiUsageService.reserve, 초과면 429)
 * 2. LLM 호출 → stop_reason=refusal이면 정상 결과(refused)로 끝
 * 3. JSON(구조화 출력)을 DTO로 파싱 + 검증. 실패(잘림 포함)하면 딱 1번만 다시 부르고, 또 실패하면 502
 * 4. LLM을 쓸 수 없으면(자격 증명·네트워크·API 오류) 503
 * 어떤 경우든 예약한 로그를 결과·토큰·지연 시간으로 채운다. 재시도는 같은 로그에 합산해 한도는 1회만 차감한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiCallExecutor {

    static final int MAX_ATTEMPTS = 2;

    private final LlmClient llmClient;
    private final AiUsageService aiUsageService;
    private final AiSystemQuota aiSystemQuota;
    private final ObjectMapper objectMapper;

    public <T> AiResult<T> execute(Long userId, LlmRequest request, Class<T> type, Predicate<T> validator) {
        Long logId = aiUsageService.reserve(userId, request.agentType(), llmClient.modelName());
        return run(logId, request, type, validator);
    }

    /**
     * 시스템 호출 (사용자 없음, AiCallLog.user = null). 사용자 한도 대신 시스템 일일 한도를 쓴다.
     * @throws BusinessException 429 시스템 한도 초과 (호출 측이 건너뛴다)
     */
    public <T> AiResult<T> executeSystem(int dailyLimit, LlmRequest request, Class<T> type, Predicate<T> validator) {
        Long logId = aiSystemQuota.reserve(request.agentType(), llmClient.modelName(), dailyLimit);
        return run(logId, request, type, validator);
    }

    private <T> AiResult<T> run(Long logId, LlmRequest request, Class<T> type, Predicate<T> validator) {
        long started = System.nanoTime();
        LlmUsage usage = LlmUsage.ZERO;
        int attempts = 0;
        try {
            while (attempts < MAX_ATTEMPTS) {
                attempts++;
                LlmResponse response = llmClient.complete(request);
                usage = usage.plus(response.usage());
                if (response.isRefusal()) {
                    aiUsageService.finish(logId, true, attempts, elapsedMs(started), usage, "REFUSAL");
                    return AiResult.refusal();
                }
                T parsed = parse(response, type, validator);
                if (parsed != null) {
                    aiUsageService.finish(logId, true, attempts, elapsedMs(started), usage, null);
                    return AiResult.ok(parsed);
                }
                log.warn("AI response invalid: agent={}, attempt={}, stopReason={}",
                        request.agentType(), attempts, response.stopReason());
            }
            aiUsageService.finish(logId, false, attempts, elapsedMs(started), usage, "INVALID_RESPONSE");
            throw new BusinessException(ErrorCode.AI_RESPONSE_INVALID);
        } catch (LlmUnavailableException e) {
            aiUsageService.finish(logId, false, attempts, elapsedMs(started), usage, e.getMessage());
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE);
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.error("AI call failed: agent={}", request.agentType(), e);
            aiUsageService.finish(logId, false, attempts, elapsedMs(started), usage,
                    "UNEXPECTED " + e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE);
        }
    }

    private <T> T parse(LlmResponse response, Class<T> type, Predicate<T> validator) {
        if (response.isTruncated() || response.text() == null || response.text().isBlank()) {
            return null;
        }
        try {
            T value = objectMapper.readValue(response.text(), type);
            return value != null && validator.test(value) ? value : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}
