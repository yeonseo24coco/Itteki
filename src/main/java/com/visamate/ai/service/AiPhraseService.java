package com.visamate.ai.service;

import com.visamate.ai.agent.AiResult;
import com.visamate.ai.agent.PhraseAgent;
import com.visamate.ai.client.LlmClient;
import com.visamate.ai.dto.PhraseGenerateResponse;
import com.visamate.ai.entity.AiPhraseCache;
import com.visamate.ai.repository.AiPhraseCacheRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * 일본어 문장 생성 + DB 캐시.
 * 같은 상황(정규화 후 동일)이면 LLM을 부르지 않고 캐시를 돌려준다 → 한도 차감·호출 로그 없음.
 * 거절(refusal) 응답은 캐시하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiPhraseService {

    static final String REFUSAL_KOREAN = "답변할 수 없는 요청이에요.";
    static final String REFUSAL_NOTE = "이 상황으로는 문장을 만들 수 없어요. 생활·행정 상황을 구체적으로 적어 다시 시도해 주세요.";

    private final PhraseAgent phraseAgent;
    private final AiPhraseCacheRepository aiPhraseCacheRepository;
    private final AiUsageService aiUsageService;
    private final LlmClient llmClient;
    private final TransactionTemplate transactionTemplate;

    public PhraseGenerateResponse generate(Long userId, String rawSituation) {
        String situation = normalize(rawSituation);
        String key = cacheKey(situation);
        String model = llmClient.modelName();

        Optional<AiPhraseCache> cached = aiPhraseCacheRepository.findByCacheKeyAndModel(key, model);
        if (cached.isPresent()) {
            AiPhraseCache c = cached.get();
            return new PhraseGenerateResponse(c.getJapanese(), c.getReading(), c.getKorean(), c.getNote(),
                    true, aiUsageService.remaining(userId));
        }

        AiResult<PhraseAgent.Output> result = phraseAgent.generate(userId, situation);
        if (result.refused()) {
            return new PhraseGenerateResponse("", "", REFUSAL_KOREAN, REFUSAL_NOTE, false,
                    aiUsageService.remaining(userId));
        }
        PhraseAgent.Output out = result.value();
        save(AiPhraseCache.create(key, situation, out.japanese().strip(), out.reading().strip(),
                out.korean().strip(), out.note().strip(), model));
        return new PhraseGenerateResponse(out.japanese().strip(), out.reading().strip(), out.korean().strip(),
                out.note().strip(), false, aiUsageService.remaining(userId));
    }

    /** 동시에 같은 상황이 들어와 둘 다 캐시를 못 찾은 경우, 늦게 저장하는 쪽은 유니크 제약에 걸리고 무시한다 */
    private void save(AiPhraseCache entry) {
        try {
            transactionTemplate.executeWithoutResult(status -> aiPhraseCacheRepository.saveAndFlush(entry));
        } catch (DataIntegrityViolationException e) {
            log.debug("phrase cache already saved by a concurrent request");
        }
    }

    /** 앞뒤 공백 제거, 연속 공백 1칸, 소문자 */
    static String normalize(String situation) {
        return situation.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static String cacheKey(String normalized) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
