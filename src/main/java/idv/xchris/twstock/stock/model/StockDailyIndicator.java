package idv.xchris.twstock.stock.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * stock_daily_indicators：全市場每日技術指標
 * - MA / N 日高低 / 均量 / 報酬率：Java SQL ETL（StockIndicatorDao）
 * - RSI / KD / MACD：Python（crawler_service/calc_indicators.py）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockDailyIndicator {
    private LocalDate tradeDate;
    private String stockId;

    // ── SQL 計算
    private BigDecimal ma5;
    private BigDecimal ma20;
    private BigDecimal ma60;
    private BigDecimal high20d;
    private BigDecimal low20d;
    private Long volAvg5;            // 前 5 日均量（股，不含當日）
    private BigDecimal return5dPct;  // 已是百分比（1.40 = 1.40%）
    private BigDecimal return20dPct;

    // ── Python 計算
    private BigDecimal rsi14;
    private BigDecimal k9;
    private BigDecimal d9;
    private BigDecimal macdDif;
    private BigDecimal macdDea;
    private BigDecimal macdHist;
}
