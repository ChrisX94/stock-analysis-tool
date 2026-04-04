package idv.xchris.twstock.stock.dao.impl;

import idv.xchris.twstock.stock.dao.StockDailyQuoteDao;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.enums.StockSortDir;
import idv.xchris.twstock.stock.enums.StockSortColumn;
import idv.xchris.twstock.stock.model.StockDailyQuote;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class StockDailyQuoteDaoImpl implements StockDailyQuoteDao {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 取得特定股票最近的 K 線資料 (例如 60 根)
     * 這是 Swift 端畫圖最需要的數據
     */
    @Override
    public List<StockDailyQuote> getHistoryQuotes(String stockId, Integer limit) {
        String sql = "SELECT * FROM stock_daily_quotes WHERE stock_id = ? " +
                "ORDER BY trade_date DESC LIMIT ?";

        return jdbcTemplate.query(sql,
                new BeanPropertyRowMapper<>(StockDailyQuote.class),
                stockId, limit);
    }

    /**
     * 取得特定日期所有股票的行情 (例如：查看今天的漲跌幅排行榜)
     */
    @Override
    public List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date, String sort, String dir) {
        String sortColumn = StockSortColumn.fromAlias(sort);
        String safeDir = StockSortDir.fromAlias(dir);
        String sql = String.format(
                "SELECT " +
                        "  q.trade_date, q.stock_id, m.stock_name, m.category, " +
                        "  q.trade_volume, q.transaction_count, q.trade_value, " +
                        "  q.open_price, q.high_price, q.low_price, q.close_price, " +
                        "  q.price_change, q.pe_ratio " +
                        "FROM stock_daily_quotes q " +
                        "INNER JOIN stock_master m ON q.stock_id = m.stock_id " + // 關鍵：關聯 Master 表
                        "WHERE q.trade_date = ? " +
                        "ORDER BY q.%s %s ",// 注意：排序建議加上表別名 q. 防止欄位衝突
                sortColumn, safeDir
        );


        return jdbcTemplate.query(sql, (rs, rowNum) -> StockQuoteWithInfoDto.builder()
                    .tradeDate(rs.getObject("trade_date", LocalDate.class))
                    .stockId(rs.getString("stock_id"))
                    .stockName(rs.getString("stock_name"))   // 來自 JOIN
                    .category(rs.getString("category"))      // 來自 JOIN
                    .tradeVolume(rs.getLong("trade_volume"))
                    .transactionCount(rs.getInt("transaction_count"))
                    .tradeValue(rs.getBigDecimal("trade_value"))
                    .openPrice(rs.getBigDecimal("open_price"))
                    .highPrice(rs.getBigDecimal("high_price"))
                    .lowPrice(rs.getBigDecimal("low_price"))
                    .closePrice(rs.getBigDecimal("close_price"))
                    .priceChange(rs.getBigDecimal("price_change"))
                    .peRatio(rs.getBigDecimal("pe_ratio"))
                    .build(), date);
    }

    @Override
    public List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date) {
        String sortColumn = StockSortColumn.VOLUME.getDbColumn();

        String safeDir = StockSortDir.DESC.getDbValue();
        String sql = String.format(
                "SELECT " +
                        "  q.trade_date, q.stock_id, m.stock_name, m.category, " +
                        "  q.trade_volume, q.transaction_count, q.trade_value, " +
                        "  q.open_price, q.high_price, q.low_price, q.close_price, " +
                        "  q.price_change, q.pe_ratio " +
                        "FROM stock_daily_quotes q " +
                        "INNER JOIN stock_master m ON q.stock_id = m.stock_id " + // 關鍵：關聯 Master 表
                        "WHERE q.trade_date = ? " +
                        "ORDER BY q.%s %s ",// 注意：排序建議加上表別名 q. 防止欄位衝突
                sortColumn, safeDir
        );

        return jdbcTemplate.query(sql, (rs, rowNum) -> StockQuoteWithInfoDto.builder()
                .tradeDate(rs.getObject("trade_date", LocalDate.class))
                .stockId(rs.getString("stock_id"))
                .stockName(rs.getString("stock_name"))   // 來自 JOIN
                .category(rs.getString("category"))      // 來自 JOIN
                .tradeVolume(rs.getLong("trade_volume"))
                .transactionCount(rs.getInt("transaction_count"))
                .tradeValue(rs.getBigDecimal("trade_value"))
                .openPrice(rs.getBigDecimal("open_price"))
                .highPrice(rs.getBigDecimal("high_price"))
                .lowPrice(rs.getBigDecimal("low_price"))
                .closePrice(rs.getBigDecimal("close_price"))
                .priceChange(rs.getBigDecimal("price_change"))
                .peRatio(rs.getBigDecimal("pe_ratio"))
                .build(), date);
    }

    /**
     * 根據日期查詢總筆數
     * @param date 交易日期 (String)
     * @return 該日期的資料總筆數
     */
    @Override
    public long countQuotesByDate(String date) {
        // 使用 COUNT(*) 查詢該條件下的總行數
        String sql = "SELECT COUNT(*) FROM stock_daily_quotes WHERE trade_date = ?";

        // queryForObject 的第二個參數指定回傳型別為 Long
        Long count = jdbcTemplate.queryForObject(sql, Long.class, date);

        // 防呆處理：如果資料庫回傳 null，則回傳 0
        return count != null ? count : 0L;
    }


}