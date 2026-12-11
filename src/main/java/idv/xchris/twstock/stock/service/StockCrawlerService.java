package idv.xchris.twstock.stock.service;

import java.util.Map;

public interface StockCrawlerService {
     Map<String,Object> executeCrawl(String dateStr);
     Map<String, Object> executeCrawlDirectlyFromPy(String dateStr);
     Map<String, Object> executeSyncMaster();
    Map<String, Object> executeRetryFailedTasks();
    /** 執行 Python 指標計算（RSI / KD / MACD），日期格式 yyyyMMdd */
    Map<String, Object> executeIndicatorCalc(String fromDate, String toDate);
    }
