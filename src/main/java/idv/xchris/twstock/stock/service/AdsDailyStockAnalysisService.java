package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyRequestDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;

import java.util.List;
import java.util.Map;

public interface AdsDailyStockAnalysisService {
    Map<String, Object> rightSideStrategy(String targetDate);
    PageResult<StockRightSideStrategyResponseDto> getRightSideStrategyList(String targetDate, Integer page, Integer size);
    PageResult<StockRightSideStrategyResponseDto> findRightSideStrategyList(StockRightSideStrategyRequestDto reqParam);
}
