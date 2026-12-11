package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.enums.StockSignal;
import idv.xchris.twstock.stock.enums.StockTick;
import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;

import java.util.List;

public interface AdsDailyStockAnalysisDao {
    int executeDailyEtl(String targetDate);
    List<AdsDailyStockAnalysis> getAnalysisByDate(String targetDate);
    List<AdsDailyStockAnalysis> findStockAnalysis(String tradeDate,
                                                  String stockIdOrStockName,
                                                  String industry,
                                                  StockSignal signal,
                                                  StockTick tickSize);
    boolean hasDataOnDate(String targetDate);

    /**
     * 近 days 個日曆日內出現過的價量訊號（不含 endDate 當天），新 → 舊
     * 格式："MM-dd 訊號"，例："12-03 高週轉率"；AI 分析的 signalHistory 使用
     */
    List<String> findSignalHistory(String stockId, String endDate, int days);
}
