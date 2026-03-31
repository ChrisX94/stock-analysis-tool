package idv.xchris.twstock.stock.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockRightSideStrategyDto {
    private LocalDate tradDate;      // 交易日期
    private String stockId;          // 證券代號
    private String stockName;        // 證券名稱
    private String industry;         // 產業分類
    private BigDecimal openPrice;    // 開盤價
    private BigDecimal closePrice;   // 收盤價
    private BigDecimal highPrice;    // 最高價
    private BigDecimal lowPrice;     // 最低價
    private Long volumeQty;          // 成交股數 (SQL BIGINT 對應 Java Long)
    private BigDecimal priceChange;  // 漲跌
    private BigDecimal changePercent; // 漲跌%
    private BigDecimal amplitude;     // 震幅
    private Integer volChange;       // 量變化
    private BigDecimal volChangePercent; // 量變化%
    private String signalType;       // 條件 (價量標籤)
    private BigDecimal tickSize;     // Tick 跳動單位
}
