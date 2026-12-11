package idv.xchris.twstock.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** LLM 回傳的分析結果（對應 system prompt 規定的 JSON 格式） */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)   // 模型多吐欄位也不會解析失敗
public class StockAiResultDto {
    private String trend;          // 多頭 / 空頭 / 盤整
    private Integer score;         // 0-100
    private List<String> signals;  // 重點訊號
    private List<String> risks;    // 風險
    private String summary;        // 50 字內總結
}