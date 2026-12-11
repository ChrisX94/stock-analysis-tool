package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.stock.model.StockDailyIndicator;

import java.util.List;
import java.util.Map;

/**
 * 全市場技術指標（stock_daily_indicators）
 * - MA / N 日高低 / 均量 / 報酬率：SQL（StockIndicatorDao）
 * - RSI / KD / MACD：Python（calc_indicators.py）
 */
public interface StockIndicatorService {

    /** 每日計算：targetDate 當天全市場指標（休市日 / 尚未爬取時 skip），日期 yyyyMMdd */
    Map<String, Object> calculateDaily(String targetDate);

    /** 回補區間 [fromDate, toDate]，日期 yyyyMMdd；第一次建表或改公式時使用 */
    Map<String, Object> backfill(String fromDate, String toDate);

    /** 單檔單日指標；查無回 null */
    StockDailyIndicator findOne(String stockId, String tradeDate);

    /** 單檔截至 endDate 的近 limit 筆指標（新 → 舊） */
    List<StockDailyIndicator> findHistory(String stockId, String endDate, int limit);
}
