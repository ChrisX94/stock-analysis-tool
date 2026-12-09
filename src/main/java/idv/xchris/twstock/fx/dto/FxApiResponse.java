package idv.xchris.twstock.fx.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 匯率服務回傳的外層格式 (與本服務的 ApiResponse 欄位相同)
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class FxApiResponse<T> {
    private int status;
    private String message;
    private T data;
    private long timestamp;
}
