package idv.xchris.twstock.ai.prompt.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptPreviewResponseDto {
    private String promptKey;
    private String provider;
    private String model;
    private String systemPrompt;      // 實際送出的完整 system prompt（含鎖定格式）
    private String userMessage;       // 實際送出的數據
    private String output;            // 模型原始輸出
    private Boolean validJson;        // 輸出是否為合法 JSON（不合法時儲存前要再調整）
    private Long latencyMs;
    private Integer promptTokens;
    private Integer completionTokens;
}
