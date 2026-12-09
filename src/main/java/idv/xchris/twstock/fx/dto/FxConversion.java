package idv.xchris.twstock.fx.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 匯率服務 (FX_Backend) /internal/fx/v1/convert 的回應 data
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class FxConversion {
    private String from;
    private String to;
    private BigDecimal amount;
    private BigDecimal result;
    /** 1 from = rate to */
    private BigDecimal rate;
    private String rateType;
    private String side;
    private boolean cross;
    private LocalDate requestedDate;
    /** 實際使用的匯率日期 */
    private LocalDate rateDate;
    private LocalDateTime quotedAt;
    /** 用了較舊的匯率 (假日 / 台銀當天抓不到) */
    private boolean fallback;
    private boolean stale;
    private String notice;
}
