package idv.xchris.twstock.ai.prompt;

import com.fasterxml.jackson.databind.ObjectMapper;
import idv.xchris.twstock.ai.client.LlmClient;
import idv.xchris.twstock.ai.client.LlmProvider;
import idv.xchris.twstock.ai.client.LlmResult;
import idv.xchris.twstock.ai.prompt.dto.AiPromptDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewRequestDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewResponseDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptSaveRequestDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiPromptServiceImpl implements AiPromptService {

    public static final String CACHE_NAME = "aiPrompt";
    private static final int MAX_CONTENT_LENGTH = 8000;
    private static final String SOURCE_DB = "DB";
    private static final String SOURCE_DEFAULT = "DEFAULT";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AiPromptRepository repository;
    private final LlmClient llmClient;

    /** 預設檔內容快取在記憶體（檔案打包在 jar 內，不會變動） */
    private final Map<PromptKey, String> defaultCache = new ConcurrentHashMap<>();

    // =====================================================================
    // 分析時取用
    // =====================================================================
    @Override
    @Cacheable(value = CACHE_NAME, key = "#key.name()")
    public ResolvedPrompt resolve(PromptKey key) {
        try {
            return repository.findFirstByPromptKeyAndActiveTrue(key.name())
                    .map(t -> new ResolvedPrompt(compose(t.getContent(), key), t.getVersion(), SOURCE_DB))
                    .orElseGet(() -> new ResolvedPrompt(compose(loadDefault(key), key), null, SOURCE_DEFAULT));
        } catch (Exception e) {
            // DB 異常時仍可分析：退回預設檔
            log.error("⚠️ 讀取 prompt [{}] 失敗，改用預設檔: {}", key, e.getMessage());
            return new ResolvedPrompt(compose(loadDefault(key), key), null, SOURCE_DEFAULT);
        }
    }

    // =====================================================================
    // 管理
    // =====================================================================
    @Override
    public List<AiPromptDto> listActive() {
        return Arrays.stream(PromptKey.values())
                .map(k -> repository.findFirstByPromptKeyAndActiveTrue(k.name())
                        .map(t -> toDto(t, k))
                        .orElseGet(() -> getDefault(k)))
                .toList();
    }

    @Override
    public List<AiPromptDto> listVersions(PromptKey key) {
        return repository.findByPromptKeyOrderByVersionDesc(key.name()).stream()
                .map(t -> toDto(t, key))
                .toList();
    }

    @Override
    public AiPromptDto getDefault(PromptKey key) {
        return AiPromptDto.builder()
                .promptKey(key.name())
                .content(loadDefault(key))
                .outputFormat(key.getOutputFormat())
                .active(false)
                .source(SOURCE_DEFAULT)
                .build();
    }

    @Override
    @Transactional
    @CacheEvict(value = CACHE_NAME, key = "#key.name()")
    public AiPromptDto save(PromptKey key, AiPromptSaveRequestDto request) {
        String content = validateContent(request == null ? null : request.getContent());

        int nextVersion = repository.findTopByPromptKeyOrderByVersionDesc(key.name())
                .map(t -> t.getVersion() + 1)
                .orElse(1);

        repository.deactivateAll(key.name());
        AiPromptTemplate saved = repository.save(AiPromptTemplate.builder()
                .promptKey(key.name())
                .version(nextVersion)
                .content(content)
                .description(request.getDescription())
                .createdBy(request.getCreatedBy())
                .active(true)
                .build());

        log.info("✅ prompt [{}] 已儲存為 v{} 並生效（by {}）", key, nextVersion, request.getCreatedBy());
        return toDto(saved, key);
    }

    @Override
    @Transactional
    @CacheEvict(value = CACHE_NAME, key = "#key.name()")
    public AiPromptDto activate(PromptKey key, int version) {
        AiPromptTemplate target = repository.findByPromptKeyAndVersion(key.name(), version)
                .orElseThrow(() -> new IllegalArgumentException("查無 prompt " + key + " v" + version));

        repository.deactivateAll(key.name());
        target.setActive(true);
        AiPromptTemplate saved = repository.save(target);

        log.info("✅ prompt [{}] 已切換到 v{}", key, version);
        return toDto(saved, key);
    }

    // =====================================================================
    // 試跑
    // =====================================================================
    @Override
    public AiPromptPreviewResponseDto preview(PromptKey key, AiPromptPreviewRequestDto request) {
        AiPromptPreviewRequestDto req = request == null ? new AiPromptPreviewRequestDto() : request;

        String systemPrompt = isBlank(req.getContent())
                ? resolve(key).getSystemPrompt()                 // 沒給草稿 → 用目前生效的版本
                : compose(validateContent(req.getContent()), key);
        if (isBlank(req.getUserMessage())) {
            // 試跑數據由 Controller 從資料庫組好（StockAiAnalyzeService），這裡不再內建寫死的範例
            throw new IllegalArgumentException("請提供試跑數據（userMessage），或指定 stockId / targetDate 由資料庫產生");
        }
        String userMessage = req.getUserMessage();
        LlmProvider provider = toProvider(req.getProvider());

        LlmResult r = llmClient.chat(provider, systemPrompt, userMessage, true);

        return AiPromptPreviewResponseDto.builder()
                .promptKey(key.name())
                .provider(r.provider().name())
                .model(r.model())
                .systemPrompt(systemPrompt)
                .userMessage(userMessage)
                .output(r.content())
                .validJson(isValidJson(r.content()))
                .latencyMs(r.latencyMs())
                .promptTokens(r.promptTokens())
                .completionTokens(r.completionTokens())
                .build();
    }

    // =====================================================================
    // 工具
    // =====================================================================
    /** 可編輯段落 + 鎖定的輸出格式 */
    private static String compose(String editable, PromptKey key) {
        return editable.strip() + "\n\n" + key.getOutputFormat().strip();
    }

    private String loadDefault(PromptKey key) {
        return defaultCache.computeIfAbsent(key, k -> {
            try (InputStream in = new ClassPathResource(k.getDefaultResource()).getInputStream()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("找不到預設 prompt 檔：" + k.getDefaultResource(), e);
            }
        });
    }

    private static String validateContent(String content) {
        if (isBlank(content)) {
            throw new IllegalArgumentException("prompt 內容不可為空");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("prompt 內容過長（" + content.length() + " 字，上限 " + MAX_CONTENT_LENGTH + "）");
        }
        return content.strip();
    }

    private static boolean isValidJson(String s) {
        if (s == null) return false;
        String json = s.replaceAll("(?s)^\\s*```(?:json)?\\s*|\\s*```\\s*$", "").trim();
        try {
            MAPPER.readTree(json);
            return json.startsWith("{");
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static AiPromptDto toDto(AiPromptTemplate t, PromptKey key) {
        return AiPromptDto.builder()
                .promptKey(t.getPromptKey())
                .version(t.getVersion())
                .content(t.getContent())
                .outputFormat(key.getOutputFormat())
                .description(t.getDescription())
                .active(t.getActive())
                .createdBy(t.getCreatedBy())
                .createdAt(t.getCreatedAt())
                .source(SOURCE_DB)
                .build();
    }

    /** 不分大小寫；空白 = LOCAL；錯誤值 → 400 */
    private static LlmProvider toProvider(String provider) {
        if (isBlank(provider)) return LlmProvider.LOCAL;
        try {
            return LlmProvider.valueOf(provider.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知的 provider：" + provider + "（可用：LOCAL、GEMINI、OPENAI）");
        }
    }
}
