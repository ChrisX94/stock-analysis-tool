package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.model.StockMaster;

import java.util.List;
import java.util.Map;

public interface StockQueryService {
    Map<String, Object> getStockFullDetail(String stockId, Integer limit);
    PageResult<StockMaster> allTWSEStockList(Integer page , Integer size);
    PageResult<StockQuoteWithInfoDto> getMarketQuoteByDate(String date, String sort, String dir, Integer page, Integer size);
    PageResult<StockQuoteWithInfoDto> getMarketQuoteByDateWithCache(String date, String sort, String dir, Integer page, Integer size);
    List<StockQuoteWithInfoDto> getAllQuoteByDate (String date);
    List<StockMaster> getAllStockDetail();

}
