package idv.xchris.twstock.stock.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockDailyQuote {

    private LocalDate tradeDate;      // 交易日期 (PK)
    private String stockId;           // 證券代號 (PK, FK)
    private Long tradeVolume;         // 成交股數
    private Integer transactionCount; // 成交筆數
    private BigDecimal tradeValue;    // 成交金額
    private BigDecimal openPrice;     // 開盤價
    private BigDecimal highPrice;     // 最高價
    private BigDecimal lowPrice;      // 最低價
    private BigDecimal closePrice;    // 收盤價
    private BigDecimal priceChange;   // 漲跌價差
    private BigDecimal peRatio;       // 本益比

    /**
     * 輔助方法：轉換為 JDBC batchUpdate 用的 Object 陣列
     */
    public Object[] toJdbcArgs() {
        return new Object[]{
                tradeDate, stockId, tradeVolume, transactionCount, tradeValue,
                openPrice, highPrice, lowPrice, closePrice, priceChange, peRatio
        };
    }
}