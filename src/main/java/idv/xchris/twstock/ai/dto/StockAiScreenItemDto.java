package idv.xchris.twstock.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class StockAiScreenItemDto {
    private String stockId;
    private Integer score;   // 0-100
    private String reason;   // 30 字內理由
}