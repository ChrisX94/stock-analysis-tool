package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.stock.dto.StockRightSideStrategyDto;

import java.util.List;
import java.util.Map;

public interface AdsDailyStockAnalysisService {
    Map<String, Object> rightSideStrategy(String targetDate);
    List<StockRightSideStrategyDto> getRightSideStrategyList(String targetDate);
}
