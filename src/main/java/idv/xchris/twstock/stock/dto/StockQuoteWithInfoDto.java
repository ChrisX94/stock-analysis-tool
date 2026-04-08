package idv.xchris.twstock.stock.dto;

import jakarta.persistence.Column;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockQuoteWithInfoDto {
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
    private String stockName;         // 證券名稱
    private String category;
    /*
     * 封裝 ResultSet 到 DTO 的轉換邏輯
     */
    public static final RowMapper<StockQuoteWithInfoDto> ROW_MAPPER = (rs, rowNum) ->
            StockQuoteWithInfoDto.builder()
                    // 處理 LocalDate (視資料庫欄位型別而定)
                    .tradeDate(rs.getObject("trade_date", LocalDate.class))
                    .stockId(rs.getString("stock_id"))
                    .stockName(rs.getString("stock_name"))
                    .category(rs.getString("category"))
                    .tradeVolume(rs.getLong("trade_volume"))
                    .transactionCount(rs.getInt("transaction_count"))
                    .tradeValue(rs.getBigDecimal("trade_value"))
                    .openPrice(rs.getBigDecimal("open_price"))
                    .highPrice(rs.getBigDecimal("high_price"))
                    .lowPrice(rs.getBigDecimal("low_price"))
                    .closePrice(rs.getBigDecimal("close_price"))
                    .priceChange(rs.getBigDecimal("price_change"))
                    .peRatio(rs.getBigDecimal("pe_ratio"))
                    .build();
}
