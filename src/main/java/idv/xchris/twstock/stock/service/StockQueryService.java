package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockDetailResponseDto;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.dto.StockSearchRequestDto;
import idv.xchris.twstock.stock.model.StockMaster;

import java.util.List;

public interface StockQueryService {
    StockDetailResponseDto getStockFullDetail(String stockId, Integer limit);
    PageResult<StockMaster> allTWSEStockList(Integer page , Integer size);
    PageResult<StockQuoteWithInfoDto> getMarketQuoteByDate(String date, String sort, String dir, Integer page, Integer size);
    PageResult<StockQuoteWithInfoDto> getMarketQuoteByDateWithCache(String date, String sort, String dir, Integer page, Integer size);
    List<StockQuoteWithInfoDto> getAllQuoteByDate (String date);
    List<StockMaster> getAllStockDetail();
    PageResult<StockQuoteWithInfoDto> advanceSearchQuery(StockSearchRequestDto reqParam);
    String getLatestTradeDate();
    void refreshLatestTradeDateCache();
}
