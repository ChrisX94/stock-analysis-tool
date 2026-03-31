package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;

import java.util.List;

public interface AdsDailyStockAnalysisDao {
    int executeDailyEtl(String targetDate);
    List<AdsDailyStockAnalysis> getAnalysisByDate(String targetDate);
    boolean hasDataOnDate(String targetDate);
}
