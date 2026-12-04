package com.dailystudy.api.admin.content.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Claude API(공식 Java SDK) 구현.
 * - 모델: app.ai.model (기본 claude-opus-5-5), 구조화 출력(output_config.format)으로 JSON 스키마를 강제한다.
 * - 타임아웃 60초, 재시도 1회(SDK 가 429·5xx·연결 오류를 재시도). 일일 호출 한도는 작업 생성 시 검사한다.
 * - 안전 분류기 거절에 대비해 서버측 대체 모델(fallbacks: "default")을 켠다.
 * - API 키가 없으면 호출하지 않고 GenerationException 으로 실패를 기록한다.
 */
@Component
public class ClaudeContentClient implements AiContentClient {

    public static final String PROMPT_VERSION = "v1";
    private static final String PROMPT_PATH = "prompts/content-generation-" + PROMPT_VERSION + ".md";

    private final String model;
    private final String systemPrompt;
    private final AnthropicClient client;

    public ClaudeContentClient(@Value("${app.ai.api-key:}") String apiKey, @Value("${app.ai.base-url}") String baseUrl,
            @Value("${app.ai.model}") String model, @Value("${app.ai.timeout-seconds}") long timeoutSeconds,
            @Value("${app.ai.max-retries}") int maxRetries) {
        this.model = model;
        this.systemPrompt = loadPrompt();
        this.client = apiKey == null || apiKey.isBlank() ? null
                : AnthropicOkHttpClient.builder()
                        .apiKey(apiKey)
                        .baseUrl(baseUrl)
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .maxRetries(maxRetries)
                        .build();
    }

    private static String loadPrompt() {
        try (InputStream in = new ClassPathResource(PROMPT_PATH).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("프롬프트 파일을 읽을 수 없습니다: " + PROMPT_PATH, e);
        }
    }

    @Override
    public String modelName() {
        return model;
    }

    static String userMessage(Request r) {
        return """
                과목: %s
                학년: %s
                챕터: %s
                챕터 설명: %s
                관리자 학습 범위 메모: %s

                만들 수량:
                - 학습자료(materials): %d건
                - 기초 확인 문제(questionSet=CHECK): %d문항
                - 기본 문제(questionSet=BASIC): %d문항
                - 심화 문제(questionSet=ADVANCED): %d문항
                """.formatted(r.subjectName(), r.grade(), r.chapterTitle(), blankAsNone(r.chapterDescription()),
                blankAsNone(r.scopeMemo()), r.materialCount(), r.checkCount(), r.basicCount(), r.advancedCount());
    }

    private static String blankAsNone(String s) {
        return s == null || s.isBlank() ? "(없음)" : s;
    }

    /** 요청 본문. 구조화 출력 스키마는 GeneratedContent 레코드에서 만들고 SDK 가 로컬에서 검증한다. */
    StructuredMessageCreateParams<GeneratedContent> buildParams(Request request) {
        return MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(systemPrompt)
                .outputConfig(GeneratedContent.class)
                .addUserMessage(userMessage(request))
                // 안전 분류기가 거절하면 서버가 범주에 맞는 모델로 다시 시도한다
                .putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
                .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
                .build();
    }

    @Override
    public Result generate(Request request) {
        if (client == null) {
            throw new GenerationException("AI API 키(AI_API_KEY)가 설정되지 않아 생성할 수 없습니다.");
        }
        StructuredMessageCreateParams<GeneratedContent> params = buildParams(request);
        StructuredMessage<GeneratedContent> response;
        try {
            response = client.messages().create(params);
        } catch (RateLimitException e) {
            throw new GenerationException("AI 호출 한도를 넘었습니다. 잠시 뒤 다시 시도하세요.", e);
        } catch (AnthropicServiceException e) {
            throw new GenerationException("AI 호출이 실패했습니다(HTTP " + e.statusCode() + ").", e);
        } catch (AnthropicIoException e) {
            throw new GenerationException("AI 서버에 연결하지 못했거나 응답 시간이 초과되었습니다.", e);
        }
        StopReason stop = response.stopReason().orElse(null);
        if (StopReason.REFUSAL.equals(stop)) {
            throw new GenerationException("AI 가 이 요청의 생성을 거절했습니다. 챕터 설명·메모를 확인하세요.");
        }
        if (StopReason.MAX_TOKENS.equals(stop)) {
            throw new GenerationException("생성 결과가 너무 길어 잘렸습니다. 수량을 줄여 다시 요청하세요.");
        }
        GeneratedContent content = response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(typed -> typed.text())
                .findFirst()
                .orElseThrow(() -> new GenerationException("AI 응답에 생성 결과가 없습니다."));
        return new Result(content, model);
    }
}
