package idv.xchris.twstock.ai.prompt.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptDto {
    private String promptKey;
    private Integer version;        // 預設檔時為 null
    private String content;         // 可編輯的部分
    private String outputFormat;    // 鎖定的輸出格式（唯讀，前端顯示用）
    private String description;
    private Boolean active;
    private String createdBy;
    private LocalDateTime createdAt;
    private String source;          // DB / DEFAULT
}
