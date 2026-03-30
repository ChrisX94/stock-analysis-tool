package idv.xchris.twstock.stock.dao.impl;

import idv.xchris.twstock.stock.dao.StockDailyQuoteDao;
import idv.xchris.twstock.stock.model.StockDailyQuote;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class StockDailyQuoteDaoImpl implements StockDailyQuoteDao {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 取得特定股票最近的 K 線資料 (例如 60 根)
     * 這是 Swift 端畫圖最需要的數據
     */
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
    public List<StockDailyQuote> getMarketQuotesByDate(String date, String sort, String dir,Integer limit, Integer offset) {
        String sortColumn;
        switch (sort.toLowerCase()) {
            case "id":
                sortColumn = "stock_id";
                break;
            case "volume":
                sortColumn = "trade_volume";
                break;
            case "count":
                sortColumn = "transaction_count";
                break;
            case "value":
                sortColumn = "trade_value";
                break;
            case "open":
                sortColumn = "open_price";
                break;
            case "high":
                sortColumn = "high_price";
                break;
            case "low":
                sortColumn = "low_price";
                break;
            case "close":
                sortColumn = "close_price";
                break;
            case "change":
                sortColumn = "price_change";
                break;
            case "pe":
                sortColumn = "pe_ratio";
                break;
            default:
                // 預設排序欄位，防止傳入非法字串
                sortColumn = "trade_volume";
        }

        String sortDir = "DESC";
        if (dir.equals("ascending")) {
            sortDir = "ASC";
        }

        String sql = String.format(
                "SELECT * FROM stock_daily_quotes WHERE trade_date = ? " +
                        "ORDER BY %s %s " +
                        "LIMIT ? OFFSET ?", sortColumn, sortDir);

        return jdbcTemplate.query(sql,
                new BeanPropertyRowMapper<>(StockDailyQuote.class),
                date, limit, offset);
    }

    /**
     * 根據日期查詢總筆數
     * @param date 交易日期 (String)
     * @return 該日期的資料總筆數
     */
    public long countQuotesByDate(String date) {
        // 使用 COUNT(*) 查詢該條件下的總行數
        String sql = "SELECT COUNT(*) FROM stock_daily_quotes WHERE trade_date = ?";

        // queryForObject 的第二個參數指定回傳型別為 Long
        Long count = jdbcTemplate.queryForObject(sql, Long.class, date);

        // 防呆處理：如果資料庫回傳 null，則回傳 0
        return count != null ? count : 0L;
    }


}