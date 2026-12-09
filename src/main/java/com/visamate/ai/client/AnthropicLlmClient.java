package com.visamate.ai.client;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.Usage;
import com.visamate.ai.config.AiProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Claude API 클라이언트 (공식 Java SDK com.anthropic:anthropic-java).
 *
 * - 모델·effort·max_tokens는 설정값. Haiku 5.5는 effort 기본이 medium이라 low를 명시한다.
 *   thinking은 지정하지 않는다(adaptive 기본). 낮은 effort에서는 간단한 요청이면 생각을 건너뛴다.
 * - 응답 형식은 구조화 출력(output_config.format = json_schema)으로 강제한다.
 * - 시스템 블록 중 cache=true인 것에 cache_control(ephemeral)을 붙여 프롬프트 캐싱한다.
 *   가변 값(사용자 입력)은 user 메시지에만 있으므로 접두부가 요청마다 바뀌지 않는다.
 * - 타임아웃은 설정값, 재시도는 SDK 기본(2회)에 맡긴다 (직접 재시도 루프 없음).
 * - 자격 증명: ANTHROPIC_API_KEY 환경변수 → 없으면 SDK 기본 자격 증명 체인(ant auth 프로필 등).
 *   둘 다 없으면 호출 시 LlmUnavailableException → 503 AI_UNAVAILABLE.
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "visamate.ai", name = "mode", havingValue = "anthropic")
public class AnthropicLlmClient implements LlmClient {

    private final AiProperties properties;
    private volatile AnthropicClient client;

    public AnthropicLlmClient(AiProperties properties) {
        this.properties = properties;
        if (!StringUtils.hasText(System.getenv("ANTHROPIC_API_KEY"))
                && !StringUtils.hasText(System.getenv("ANTHROPIC_AUTH_TOKEN"))) {
            log.warn("visamate.ai.mode=anthropic 인데 ANTHROPIC_API_KEY 환경변수가 없습니다. "
                    + "SDK 기본 자격 증명(ant auth login 프로필 등)을 시도하고, 그것도 없으면 AI 요청은 503 AI_UNAVAILABLE 입니다.");
        }
        log.info("AI mode=anthropic, model={}, effort={}", properties.model(), properties.effort());
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        MessageCreateParams params = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(request.maxTokens())
                .systemOfTextBlockParams(systemBlocks(request.systemBlocks()))
                .outputConfig(OutputConfig.builder()
                        .effort(OutputConfig.Effort.of(properties.effort()))
                        .format(JsonOutputFormat.builder().schema(schema(request.jsonSchema())).build())
                        .build())
                .addUserMessage(request.userMessage())
                .build();
        try {
            Message message = client().messages().create(params);
            String text = message.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(TextBlock::text)
                    .collect(Collectors.joining());
            String stopReason = message.stopReason().map(StopReason::asString).orElse(null);
            return new LlmResponse(text, stopReason, usage(message.usage()));
        } catch (AnthropicServiceException e) {
            // 메시지 본문에는 요청 내용이 섞일 수 있어 상태 코드·종류만 남긴다
            String type = e.type().map(Object::toString).orElse("unknown");
            log.error("Claude API error: status={}, type={}", e.statusCode(), type);
            throw new LlmUnavailableException("API_ERROR status=" + e.statusCode() + " type=" + type, e);
        } catch (AnthropicException e) {
            log.error("Claude API unavailable ({}). ANTHROPIC_API_KEY 등 자격 증명과 네트워크를 확인하세요.",
                    e.getClass().getSimpleName());
            throw new LlmUnavailableException("UNAVAILABLE " + e.getClass().getSimpleName(), e);
        }
    }

    @Override
    public String modelName() {
        return properties.model();
    }

    private AnthropicClient client() {
        AnthropicClient current = client;
        if (current == null) {
            synchronized (this) {
                if (client == null) {
                    try {
                        client = AnthropicOkHttpClient.builder()
                                .fromEnv()
                                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                                .build();
                    } catch (RuntimeException e) {
                        log.error("Claude API 클라이언트를 만들지 못했습니다 ({}). ANTHROPIC_API_KEY 환경변수를 설정하세요.",
                                e.getClass().getSimpleName());
                        throw new LlmUnavailableException("CLIENT_INIT_FAILED " + e.getClass().getSimpleName(), e);
                    }
                }
                current = client;
            }
        }
        return current;
    }

    private static List<TextBlockParam> systemBlocks(List<LlmRequest.SystemBlock> blocks) {
        return blocks.stream()
                .map(block -> {
                    TextBlockParam.Builder builder = TextBlockParam.builder().text(block.text());
                    if (block.cache()) {
                        builder.cacheControl(CacheControlEphemeral.builder().build());
                    }
                    return builder.build();
                })
                .toList();
    }

    private static JsonOutputFormat.Schema schema(Map<String, Object> jsonSchema) {
        JsonOutputFormat.Schema.Builder builder = JsonOutputFormat.Schema.builder();
        jsonSchema.forEach((key, value) -> builder.putAdditionalProperty(key, JsonValue.from(value)));
        return builder.build();
    }

    private static LlmUsage usage(Usage usage) {
        return new LlmUsage(usage.inputTokens(), usage.outputTokens(),
                usage.cacheReadInputTokens().orElse(0L), usage.cacheCreationInputTokens().orElse(0L));
    }

    @PreDestroy
    void close() {
        AnthropicClient current = client;
        if (current != null) {
            current.close();
        }
    }
}
