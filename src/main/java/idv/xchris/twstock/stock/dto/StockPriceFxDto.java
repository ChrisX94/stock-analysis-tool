package idv.xchris.twstock.stock.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 個股最新收盤價換算成外幣
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockPriceFxDto {
    private String stockId;
    private String stockName;
    private LocalDate tradeDate;
    private BigDecimal closePriceTwd;
    private String currency;
    private BigDecimal closePrice;
    /** 1 TWD = rate currency */
    private BigDecimal rate;
    private String rateType;
    private String side;
    /** 實際使用的匯率日期 (與 tradeDate 不同代表用了較舊的匯率) */
    private LocalDate rateDate;
    private boolean fallback;
    private String notice;
}
