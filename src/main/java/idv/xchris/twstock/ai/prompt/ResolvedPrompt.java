package idv.xchris.twstock.ai.prompt;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 實際要送給模型的 system prompt（可編輯段落 + 鎖定的輸出格式）。
 * 一般 class（非 record）+ 無參建構子：確保能被 Redis JSON 序列化器正常存取。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResolvedPrompt {
    private String systemPrompt;
    private Integer version;    // DB 版本；使用預設檔時為 null
    private String source;      // DB / DEFAULT
}
