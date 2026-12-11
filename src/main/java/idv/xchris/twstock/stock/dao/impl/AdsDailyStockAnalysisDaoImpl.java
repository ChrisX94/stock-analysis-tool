package idv.xchris.twstock.stock.dao.impl;

import idv.xchris.twstock.stock.dao.AdsDailyStockAnalysisDao;
import idv.xchris.twstock.stock.enums.StockSignal;
import idv.xchris.twstock.stock.enums.StockTick;
import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Repository
public class AdsDailyStockAnalysisDaoImpl implements AdsDailyStockAnalysisDao {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 執行盤後分析 ETL：清理舊資料並運算新結果存入實體表
     *
     * @param targetDate 處理日期 (格式: yyyyMMdd)
     */
    @Override
    @Transactional // 確保刪除與插入是一個原子操作
    public int executeDailyEtl(String targetDate) {
        // 1. 先清理當天舊資料 (確保資料冪等性)
        String deleteSql = "DELETE FROM ads_daily_stock_analysis WHERE trade_date = ?";
        jdbcTemplate.update(deleteSql, targetDate);

        StringBuilder sql = new StringBuilder();
        // 1. 插入目標表
        sql.append("INSERT INTO ads_daily_stock_analysis ");
        sql.append("    (trade_date, stock_id, stock_name, industry, open_price, close_price, high_price, low_price, ");
        sql.append("     volume_qty, price_change, change_percent, amplitude, vol_change, vol_change_percent, ");
        sql.append("     signal_type, tick_size) ");

        // 2. BaseSource: 基礎資料撈取，過濾掉非個股類別
        sql.append("WITH BaseSource AS ( ");
        sql.append("    SELECT q.trade_date, q.stock_id, m.stock_name, m.category, q.trade_volume, ");
        sql.append("           q.open_price, q.high_price, q.low_price, q.close_price, q.price_change ");
        sql.append("    FROM stock_daily_quotes q ");
        sql.append("    INNER JOIN stock_master m ON q.stock_id = m.stock_id ");
        sql.append("    WHERE m.category NOT IN ('ETF', '受益證券', 'ETN') ");
        // 只取近 20 個日曆日：LAG 只需要前一交易日，不必掃全部歷史（20 天足以涵蓋春節長假）
        sql.append("      AND q.trade_date BETWEEN DATE_SUB(?, INTERVAL 20 DAY) AND ? ");
        sql.append("), ");

        // 3. CalculatedMetrics: 計算層 (計算漲跌幅、震幅與前日成交量)
        sql.append("CalculatedMetrics AS ( ");
        sql.append("    SELECT *, ");
        sql.append("           price_change / NULLIF((close_price - price_change), 0) AS chg_pct, "); // 漲跌% (小數)
        sql.append("           (high_price - low_price) / NULLIF(open_price, 0) AS amp, ");          // 震幅 (小數)
        sql.append("           LAG(trade_volume) OVER (PARTITION BY stock_id ORDER BY trade_date) AS prev_vol, ");
        sql.append("           LAG(price_change) OVER (PARTITION BY stock_id ORDER BY trade_date) AS prev_price_chg ");
        sql.append("    FROM BaseSource ");
        sql.append("), ");

        // 4. FinalSignals: 預處理數值與計算量變化百分比
        sql.append("FinalSignals AS ( ");
        sql.append("    SELECT *, ");
        sql.append("           ROUND(chg_pct, 4) AS final_chg_pct, ");
        sql.append("           ROUND(amp, 4) AS final_amp, ");
        sql.append("           (trade_volume - prev_vol) AS final_vol_change, ");
        sql.append("           ROUND((trade_volume - prev_vol) / NULLIF(prev_vol, 0), 4) AS final_vol_chg_pct ");
        sql.append("    FROM CalculatedMetrics ");
        sql.append(") ");

        // 5. 最終輸出與條件判斷
        sql.append("SELECT ");
        sql.append("    trade_date, stock_id, stock_name, category, ");
        sql.append("    open_price, close_price, high_price, low_price, trade_volume, ");
        sql.append("    price_change, final_chg_pct, final_amp, final_vol_change, final_vol_chg_pct, ");

        // 依照 Python tick_file 優先順序進行標記
        sql.append("    CASE ");
        // A. 價跌量增邏輯: 1.成交量達標 2.價跌 3.量增>100% 4.前日為漲
        sql.append("        WHEN ((close_price >= 100 AND trade_volume >= 6000000) OR (close_price < 100 AND trade_volume > 10000000)) ");
        sql.append("             AND price_change < 0 AND final_vol_chg_pct > 1.0 AND prev_price_chg > 0 ");
        sql.append("             THEN '價跌(-)量增(+) & 高週轉率' ");

        // B. 價增量減邏輯: 1.成交量達標 2.價增 3.量縮>30%
        sql.append("        WHEN ((close_price >= 100 AND trade_volume >= 6000000) OR (close_price < 100 AND trade_volume > 10000000)) ");
        sql.append("             AND price_change >= 0 AND final_vol_chg_pct < -0.3 ");
        sql.append("             THEN '價增(+)量減(-) & 高週轉率' ");

        // C. 高週轉率邏輯: 1.成交量達標 2.(震幅 > 5% OR 漲跌幅絕對值 > 5%)
        sql.append("        WHEN ((close_price >= 100 AND trade_volume >= 6000000) OR (close_price < 100 AND trade_volume > 10000000)) ");
        sql.append("             AND (final_amp > 0.05 OR ABS(final_chg_pct) > 0.05) ");
        sql.append("             THEN '高週轉率' ");
        sql.append("    END AS signal_type, ");

        // 台灣股市 Tick Size 判斷 (台股升降單位)
        sql.append("    CASE ");
        sql.append("        WHEN close_price < 10 THEN 0.01 WHEN close_price < 50 THEN 0.05 ");
        sql.append("        WHEN close_price < 100 THEN 0.1 WHEN close_price < 500 THEN 0.5 ");
        sql.append("        WHEN close_price < 1000 THEN 1 ELSE 5 ");
        sql.append("    END AS tick_size ");

        sql.append("FROM FinalSignals ");

        // 過濾條件 (WHERE)
        sql.append("WHERE trade_date = ? ");
        sql.append("  AND close_price BETWEEN 55 AND 2000 "); // 依照 Python 最後篩選範圍
        sql.append("  AND ( ");
        // 必須符合成交量門檻 (100元以上6000張 / 100元以下10000張)
        sql.append("      ((close_price >= 100 AND trade_volume >= 6000000) OR (close_price < 100 AND trade_volume > 10000000)) ");
        sql.append("      AND ( ");
        // 且必須符合任一信號條件
        sql.append("          (price_change < 0 AND final_vol_chg_pct > 1.0 AND prev_price_chg > 0) "); // 價跌量增
        sql.append("          OR (price_change >= 0 AND final_vol_chg_pct < -0.3) ");                 // 價增量減
        sql.append("          OR (final_amp > 0.05 OR ABS(final_chg_pct) > 0.05) ");                  // 高週轉
        sql.append("      ) ");
        sql.append("  ) ");
        sql.append("ORDER BY close_price DESC ");
        // 執行
        // 參數依序：BaseSource 範圍起、BaseSource 範圍迄、最終 WHERE trade_date
        int rows = jdbcTemplate.update(sql.toString(), targetDate, targetDate, targetDate);
        log.info("[ETL Process] 日期: {} 分析完成，寫入實體表筆數: {}", targetDate, rows);
        return rows;
    }

    @Override
    public List<AdsDailyStockAnalysis> getAnalysisByDate(String targetDate) {
        String sql = "SELECT * FROM ads_daily_stock_analysis WHERE trade_date = ? ORDER BY tick_size, close_price ";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(AdsDailyStockAnalysis.class), targetDate);
    }

    @Override
    public List<AdsDailyStockAnalysis> findStockAnalysis(String tradeDate,
                                                         String stockIdOrStockName,
                                                         String industry,
                                                         StockSignal signal,
                                                         StockTick tickSize) {
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM ads_daily_stock_analysis WHERE 1 = 1 ");
        if (tradeDate != null && !tradeDate.isEmpty()) {
            sql.append("AND trade_date = ? ");
            params.add(tradeDate);
        }
        if (stockIdOrStockName != null && !stockIdOrStockName.isEmpty()) {
            sql.append("AND (stock_id LIKE ? OR stock_name LIKE ? ) ");
            String searchPattern = "%" + stockIdOrStockName + "%";
            params.add(searchPattern);
            params.add(searchPattern);
        }
        if (industry != null && !industry.isEmpty()) {
            sql.append("AND industry LIKE ? ");
            String searchPatternInd = "%" + industry + "%";
            params.add(searchPatternInd);
        }
        if (signal != null) {
            sql.append("AND signal_type = ? ");
            params.add(signal.getDescription());
        }
        if (tickSize != null) {
            sql.append("AND tick_size = ? ");
            params.add(tickSize.getTickSize());
        }
        sql.append(" ORDER BY trade_date DESC, close_price DESC ");
        return jdbcTemplate.query(sql.toString(), new BeanPropertyRowMapper<>(AdsDailyStockAnalysis.class), params.toArray());
    }

    @Override
    public boolean hasDataOnDate(String targetDate) {
        String sql = "SELECT COUNT(*) FROM stock_daily_quotes WHERE trade_date = ? LIMIT 1";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, targetDate);
        return count != null && count > 0;
    }

    /**
     * 近 days 個日曆日內出現過的訊號，新 → 舊
     * trade_date < endDate（不含當天）：當天的訊號已放在 AI context 的 signal 欄位，避免重複
     */
    @Override
    public List<String> findSignalHistory(String stockId, String endDate, int days) {
        String sql = "SELECT trade_date, signal_type FROM ads_daily_stock_analysis " +
                     "WHERE stock_id = ? AND trade_date < ? " +
                     "AND trade_date >= DATE_SUB(?, INTERVAL ? DAY) " +
                     "AND signal_type IS NOT NULL " +
                     "ORDER BY trade_date DESC";
        return jdbcTemplate.query(sql,
                (rs, i) -> rs.getDate("trade_date").toLocalDate().toString().substring(5)
                           + " " + rs.getString("signal_type"),
                stockId, endDate, endDate, days);
    }
}
