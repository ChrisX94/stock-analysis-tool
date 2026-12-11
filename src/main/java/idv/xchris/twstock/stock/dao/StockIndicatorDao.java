package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.model.StockDailyIndicator;

import java.util.List;

public interface StockIndicatorDao {

    /** 計算 [fromDate, toDate] 每個交易日全市場的 MA / 高低 / 均量 / 報酬，upsert 進 stock_daily_indicators */
    int upsertMaIndicators(String fromDate, String toDate);

    /** 取單檔單日指標；查無回 null */
    StockDailyIndicator findOne(String stockId, String tradeDate);

    /** 取單檔截至 endDate 的近 limit 筆指標（新 → 舊） */
    List<StockDailyIndicator> findHistory(String stockId, String endDate, int limit);
}
