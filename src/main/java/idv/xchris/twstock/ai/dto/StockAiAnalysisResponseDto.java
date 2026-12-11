package idv.xchris.twstock.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockAiAnalysisResponseDto {
    private String stockId;
    private String stockName;
    private LocalDate tradeDate;
    private StockAiResultDto result;   // 分析內容
    private String provider;           // 實際使用的 LOCAL / GEMINI / OPENAI
    private String model;              // 實際使用的模型名稱
    private long latencyMs;            // 耗時
    private Integer promptTokens;
    private Integer completionTokens;
    private boolean fallback;          // 是否因地端失敗改走雲端
    private boolean parseError;        // 模型回傳不是合法 JSON
    private Integer promptVersion;     // 使用的 prompt 版本（ai_prompt_template.version；預設檔時為 null）
}