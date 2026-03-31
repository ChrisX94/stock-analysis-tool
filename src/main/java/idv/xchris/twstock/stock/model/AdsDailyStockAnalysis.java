package idv.xchris.twstock.stock.model;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 盤後選股分析結果 VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdsDailyStockAnalysis {
    private Long id;
    private LocalDate tradeDate;      // 交易日期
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
    private LocalDateTime createdAt; // 建立時間
}
