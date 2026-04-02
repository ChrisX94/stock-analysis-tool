package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.stock.dto.StockRightSideStrategyRequestDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;

import java.util.List;
import java.util.Map;

public interface AdsDailyStockAnalysisService {
    Map<String, Object> rightSideStrategy(String targetDate);
    List<StockRightSideStrategyResponseDto> getRightSideStrategyList(String targetDate);
    List<StockRightSideStrategyResponseDto> findRightSideStrategyList(StockRightSideStrategyRequestDto reqParam);
}
