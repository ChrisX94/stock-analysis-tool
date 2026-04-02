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
}
