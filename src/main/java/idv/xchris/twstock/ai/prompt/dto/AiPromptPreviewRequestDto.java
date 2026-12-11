package idv.xchris.twstock.ai.prompt.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptPreviewRequestDto {
    private String content;       // 草稿內容；空白 = 用目前生效的版本
    private String provider;      // LOCAL / GEMINI / OPENAI；空白 = LOCAL
    private String userMessage;   // 要分析的數據；空白 = 依 stockId / targetDate 從資料庫產生
    private String stockId;       // ANALYZE 試跑用的股票；空白 = 2330
    private String targetDate;    // yyyyMMdd；空白 = 最近交易日
}
