package idv.xchris.twstock.ai.prompt.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiPromptSaveRequestDto {
    private String content;       // 必填：可編輯的部分（不含輸出格式）
    private String description;   // 選填：這版改了什麼
    private String createdBy;     // 選填：修改者
}
