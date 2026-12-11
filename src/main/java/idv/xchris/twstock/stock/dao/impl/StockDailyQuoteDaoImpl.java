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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
     * 截至 endDate（含）的近 limit 筆 K 線，新 → 舊
     * AI 分析過去某一天時使用，避免拿到「最新」行情而不是該日行情
     */
    @Override
    public List<StockDailyQuote> getHistoryQuotes(String stockId, String endDate, Integer limit) {
        String sql = "SELECT * FROM stock_daily_quotes WHERE stock_id = ? AND trade_date <= ? " +
                "ORDER BY trade_date DESC LIMIT ?";

        return jdbcTemplate.query(sql,
                new BeanPropertyRowMapper<>(StockDailyQuote.class),
                stockId, endDate, limit);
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

        return jdbcTemplate.query(sql, StockQuoteWithInfoDto.ROW_MAPPER, date);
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
        return jdbcTemplate.query(sql, StockQuoteWithInfoDto.ROW_MAPPER, date);
    }

    /**
     * 搜尋特定日期所有股票的行情
     */
    @Override
    public List<StockQuoteWithInfoDto> advanceSearchMarketQuotes(
            String tradeDate, String keyWord, String category,
            Long minTradeVolume, Long maxTradeVolume,
            Integer minTransactionCount, Integer maxTransactionCount,
            BigDecimal minTradeValue, BigDecimal maxTradeValue,
            BigDecimal minClosePrice, BigDecimal maxClosePrice,
            BigDecimal minPeRatio, BigDecimal maxPeRatio,
            String sort, String dir) {

        // 1. params 必須改為 List<Object> 才能裝下不同型別的數值
        List<Object> params = new ArrayList<>();
        StringBuilder sqlSb = new StringBuilder(
                """
                SELECT q.trade_date, q.stock_id, m.stock_name, m.category, q.trade_volume, 
                q.transaction_count, q.trade_value, q.open_price, q.high_price, q.low_price, 
                q.close_price, q.price_change, q.pe_ratio 
                FROM stock_daily_quotes q 
                INNER JOIN stock_master m ON q.stock_id = m.stock_id 
                WHERE 1 = 1 
                """
        );

        // 2. 字串條件處理
        if (tradeDate != null && !tradeDate.isEmpty()) {
            sqlSb.append("AND q.trade_date = ? ");
            params.add(tradeDate);
        }
        if (keyWord != null && !keyWord.isEmpty()) {
            sqlSb.append("AND (q.stock_id LIKE ? OR m.stock_name LIKE ? ) ");
            String pattern = "%" + keyWord + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (category != null && !category.isEmpty()) {
            sqlSb.append("AND m.category LIKE ? ");
            params.add("%" + category + "%");
        }

        if (minTradeVolume != null) {
            sqlSb.append("AND q.trade_volume >= ? ");
            params.add(minTradeVolume);
        }
        if (maxTradeVolume != null) {
            sqlSb.append("AND q.trade_volume <= ? ");
            params.add(maxTradeVolume);
        }
        if (minTransactionCount != null) {
            sqlSb.append("AND q.transaction_count >= ? ");
            params.add(minTransactionCount);
        }
        if (maxTransactionCount != null) {
            sqlSb.append("AND q.transaction_count <= ? ");
            params.add(maxTransactionCount);
        }
        if (minTradeValue != null) {
            sqlSb.append("AND q.trade_value >= ? ");
            params.add(minTradeValue);
        }
        if (maxTradeValue != null) {
            sqlSb.append("AND q.trade_value <= ? ");
            params.add(maxTradeValue);
        }
        if (minClosePrice != null) {
            sqlSb.append("AND q.close_price >= ? ");
            params.add(minClosePrice);
        }
        if (maxClosePrice != null) {
            sqlSb.append("AND q.close_price <= ? ");
            params.add(maxClosePrice);
        }
        if (minPeRatio != null) {
            sqlSb.append("AND q.pe_ratio >= ? ");
            params.add(minPeRatio);
        }
        if (maxPeRatio != null) {
            sqlSb.append("AND q.pe_ratio <= ? ");
            params.add(maxPeRatio);
        }

        String dbSortCol = StockSortColumn.fromAlias(sort);
        String dbSortDir = StockSortDir.fromAlias(dir);
        sqlSb.append(" ORDER BY ").append(dbSortCol).append(" ").append(dbSortDir);

        return jdbcTemplate.query(sqlSb.toString(), StockQuoteWithInfoDto.ROW_MAPPER, params.toArray());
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

    @Override
    public String getLatestTradeDate(){
        String sql = "SELECT trade_date FROM stock_daily_quotes ORDER BY trade_date DESC LIMIT 1;";
        LocalDate latestTradeDate =  jdbcTemplate.queryForObject(sql, LocalDate.class);
        if (latestTradeDate == null) {
            return "";
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd");
        return latestTradeDate.format(formatter);
    }

}