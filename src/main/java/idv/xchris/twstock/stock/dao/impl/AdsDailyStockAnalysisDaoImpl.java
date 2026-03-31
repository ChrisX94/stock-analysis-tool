package idv.xchris.twstock.stock.dao.impl;

import idv.xchris.twstock.stock.dao.AdsDailyStockAnalysisDao;
import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class AdsDailyStockAnalysisDaoImpl implements AdsDailyStockAnalysisDao {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 執行盤後分析 ETL：清理舊資料並運算新結果存入實體表
     * @param targetDate 處理日期 (格式: yyyyMMdd)
     */
    @Override
    @Transactional // 確保刪除與插入是一個原子操作
    public int executeDailyEtl(String targetDate) {
        // 1. 先清理當天舊資料 (確保資料冪等性)
        String deleteSql = "DELETE FROM ads_daily_stock_analysis WHERE trade_date = ?";
        jdbcTemplate.update(deleteSql, targetDate);

        // 1. 寫入目標表與欄位定義
        StringBuilder sql = new StringBuilder();
        sql.append("INSERT INTO ads_daily_stock_analysis ");
        sql.append("    (trade_date, stock_id, stock_name, industry, open_price, close_price, high_price, low_price, ");
        sql.append("     volume_qty, price_change, change_percent, amplitude, vol_change, vol_change_percent, ");
        sql.append("     signal_type, tick_size) ");

        // 2. BaseSource: 基礎資料撈取
        sql.append("WITH BaseSource AS ( ");
        sql.append("    SELECT q.trade_date, q.stock_id, m.stock_name, m.category, q.trade_volume, ");
        sql.append("           q.open_price, q.high_price, q.low_price, q.close_price, q.price_change ");
        sql.append("    FROM stock_daily_quotes q ");
        sql.append("    INNER JOIN stock_master m ON q.stock_id = m.stock_id ");
        sql.append("    WHERE m.category NOT IN ('ETF', '受益證券', 'ETN') ");
        sql.append("), ");

        // 3. CalculatedMetrics: 運算層
        sql.append("CalculatedMetrics AS ( ");
        sql.append("    SELECT *, ");
        sql.append("           price_change / NULLIF((close_price - price_change), 0) AS chg_pct, ");
        sql.append("           (high_price - low_price) / NULLIF(open_price, 0) AS amp, ");
        sql.append("           LAG(trade_volume) OVER (PARTITION BY stock_id ORDER BY trade_date) AS prev_vol, ");
        sql.append("           LAG(price_change) OVER (PARTITION BY stock_id ORDER BY trade_date) AS prev_price_chg ");
        sql.append("    FROM BaseSource ");
        sql.append("), ");

        // 4. FinalSignals: 預處理數值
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

        // 依照你原始 Python 邏輯順序標記標籤
        sql.append("    CASE ");
        sql.append("        WHEN price_change < 0 AND final_vol_chg_pct > 1.0 AND prev_price_chg > 0 ");
        sql.append("             THEN '價跌(-)量增(+) & 高週轉率' ");
        sql.append("        WHEN price_change >= 0 AND final_vol_chg_pct < -0.3 ");
        sql.append("             THEN '價增(+)量減(-) & 高週轉率' ");
        sql.append("        WHEN final_amp > 0.05 OR ABS(final_chg_pct) > 0.05 ");
        sql.append("             THEN '高週轉率' ");
        sql.append("    END AS signal_type, ");

        // Tick 判斷
        sql.append("    CASE ");
        sql.append("        WHEN close_price < 10 THEN 0.01 WHEN close_price < 50 THEN 0.05 ");
        sql.append("        WHEN close_price < 100 THEN 0.1 WHEN close_price < 500 THEN 0.5 ");
        sql.append("        WHEN close_price < 1000 THEN 1 ELSE 5 ");
        sql.append("    END AS tick_size ");

        sql.append("FROM FinalSignals ");

        // 過濾條件
        sql.append("WHERE trade_date = ? ");
//        sql.append("  AND close_price BETWEEN 55 AND 2000 ");
        sql.append("  AND ( ");
        sql.append("      (price_change < 0 AND final_vol_chg_pct > 1.0 AND prev_price_chg > 0) ");
        sql.append("      OR (price_change >= 0 AND final_vol_chg_pct < -0.3) ");
        sql.append("      OR (final_amp > 0.05 OR ABS(final_chg_pct) > 0.05) ");
        sql.append("  ) ");
        sql.append("ORDER BY close_price DESC ");
        // 3. 執行 Insert 運算
        int rows = jdbcTemplate.update(sql.toString(), targetDate);
        System.out.println("[ETL Process] 日期: " + targetDate + " 分析完成，寫入實體表筆數: " + rows);
        return rows;
    }

    @Override
    public List<AdsDailyStockAnalysis> getAnalysisByDate(String targetDate){
        String sql = "SELECT * FROM ads_daily_stock_analysis WHERE trade_date = ? ORDER BY tick_size, close_price ";
        return jdbcTemplate.query(sql, new BeanPropertyRowMapper<>(AdsDailyStockAnalysis.class), targetDate);
    }

    @Override
    public boolean hasDataOnDate(String targetDate) {
        String sql = "SELECT COUNT(*) FROM stock_daily_quotes WHERE trade_date = ? LIMIT 1";
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, targetDate);
        return count != null && count > 0;
    }
}
