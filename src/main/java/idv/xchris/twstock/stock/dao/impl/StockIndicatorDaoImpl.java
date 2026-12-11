package idv.xchris.twstock.stock.dao.impl;

import idv.xchris.twstock.stock.dao.StockIndicatorDao;
import idv.xchris.twstock.stock.model.StockDailyIndicator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.util.List;

@Slf4j
@Repository
@RequiredArgsConstructor
public class StockIndicatorDaoImpl implements StockIndicatorDao {

    private final JdbcTemplate jdbcTemplate;

    /**
     * MA 類指標計算（MySQL 8 視窗函數）。
     * - Base 只取 [fromDate - 120 日曆日, toDate]：120 日曆日 ≈ 80 交易日，足夠算 MA60，不掃全部歷史（效能關鍵）。
     * - COUNT(*) OVER w = n：資料不足 n 天（新上市）時存 NULL，不算出錯誤的均線。
     * - 外層包 derived table c，ON DUPLICATE KEY UPDATE 才能引用 c.xxx；
     *   只更新 MA 類欄位，不會動到 Python 寫入的 RSI / KD / MACD，重跑安全（冪等）。
     */
    private static final String UPSERT_MA_SQL = """
            INSERT INTO stock_daily_indicators
                (trade_date, stock_id, ma5, ma20, ma60, high_20d, low_20d, vol_avg5, return_5d_pct, return_20d_pct)
            SELECT * FROM (
                WITH Base AS (
                    SELECT q.trade_date, q.stock_id, q.close_price, q.high_price, q.low_price, q.trade_volume
                    FROM stock_daily_quotes q
                    WHERE q.trade_date BETWEEN DATE_SUB(?, INTERVAL 120 DAY) AND ?
                      AND q.close_price IS NOT NULL
                ),
                Calc AS (
                    SELECT trade_date, stock_id,
                        CASE WHEN COUNT(*) OVER w5  = 5  THEN ROUND(AVG(close_price) OVER w5, 2)  END AS ma5,
                        CASE WHEN COUNT(*) OVER w20 = 20 THEN ROUND(AVG(close_price) OVER w20, 2) END AS ma20,
                        CASE WHEN COUNT(*) OVER w60 = 60 THEN ROUND(AVG(close_price) OVER w60, 2) END AS ma60,
                        CASE WHEN COUNT(*) OVER w20 = 20 THEN MAX(high_price) OVER w20 END AS high_20d,
                        CASE WHEN COUNT(*) OVER w20 = 20 THEN MIN(low_price)  OVER w20 END AS low_20d,
                        CASE WHEN COUNT(*) OVER w5p = 5  THEN ROUND(AVG(trade_volume) OVER w5p) END AS vol_avg5,
                        ROUND((close_price / NULLIF(LAG(close_price, 5)  OVER o, 0) - 1) * 100, 2) AS return_5d_pct,
                        ROUND((close_price / NULLIF(LAG(close_price, 20) OVER o, 0) - 1) * 100, 2) AS return_20d_pct
                    FROM Base
                    WINDOW
                        o   AS (PARTITION BY stock_id ORDER BY trade_date),
                        w5  AS (o ROWS 4 PRECEDING),
                        w20 AS (o ROWS 19 PRECEDING),
                        w60 AS (o ROWS 59 PRECEDING),
                        w5p AS (o ROWS BETWEEN 5 PRECEDING AND 1 PRECEDING)
                )
                SELECT * FROM Calc WHERE trade_date BETWEEN ? AND ?
            ) AS c
            ON DUPLICATE KEY UPDATE
                ma5 = c.ma5, ma20 = c.ma20, ma60 = c.ma60,
                high_20d = c.high_20d, low_20d = c.low_20d, vol_avg5 = c.vol_avg5,
                return_5d_pct = c.return_5d_pct, return_20d_pct = c.return_20d_pct
            """;

    private static final RowMapper<StockDailyIndicator> ROW_MAPPER = (rs, i) -> {
        Date d = rs.getDate("trade_date");
        long volAvg5Raw = rs.getLong("vol_avg5");
        Long volAvg5 = rs.wasNull() ? null : volAvg5Raw;   // wasNull 必須緊接在 getLong 之後判斷
        return StockDailyIndicator.builder()
                .tradeDate(d == null ? null : d.toLocalDate())
                .stockId(rs.getString("stock_id"))
                .ma5(rs.getBigDecimal("ma5"))
                .ma20(rs.getBigDecimal("ma20"))
                .ma60(rs.getBigDecimal("ma60"))
                .high20d(rs.getBigDecimal("high_20d"))
                .low20d(rs.getBigDecimal("low_20d"))
                .volAvg5(volAvg5)
                .return5dPct(rs.getBigDecimal("return_5d_pct"))
                .return20dPct(rs.getBigDecimal("return_20d_pct"))
                .rsi14(rs.getBigDecimal("rsi14"))
                .k9(rs.getBigDecimal("k9"))
                .d9(rs.getBigDecimal("d9"))
                .macdDif(rs.getBigDecimal("macd_dif"))
                .macdDea(rs.getBigDecimal("macd_dea"))
                .macdHist(rs.getBigDecimal("macd_hist"))
                .build();
    };

    private static final String SELECT_COLUMNS =
            "SELECT trade_date, stock_id, ma5, ma20, ma60, high_20d, low_20d, vol_avg5, " +
            "return_5d_pct, return_20d_pct, rsi14, k9, d9, macd_dif, macd_dea, macd_hist " +
            "FROM stock_daily_indicators ";

    @Override
    @Transactional
    public int upsertMaIndicators(String fromDate, String toDate) {
        int rows = jdbcTemplate.update(UPSERT_MA_SQL, fromDate, toDate, fromDate, toDate);
        // MySQL upsert：新增算 1、更新算 2，所以重跑時筆數約為 2 倍，屬正常
        log.info("[Indicator ETL] MA 指標 {} ~ {} 完成，影響筆數: {}", fromDate, toDate, rows);
        return rows;
    }

    @Override
    public StockDailyIndicator findOne(String stockId, String tradeDate) {
        List<StockDailyIndicator> list = jdbcTemplate.query(
                SELECT_COLUMNS + "WHERE stock_id = ? AND trade_date = ?",
                ROW_MAPPER, stockId, tradeDate);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<StockDailyIndicator> findHistory(String stockId, String endDate, int limit) {
        return jdbcTemplate.query(
                SELECT_COLUMNS + "WHERE stock_id = ? AND trade_date <= ? ORDER BY trade_date DESC LIMIT ?",
                ROW_MAPPER, stockId, endDate, limit);
    }
}
