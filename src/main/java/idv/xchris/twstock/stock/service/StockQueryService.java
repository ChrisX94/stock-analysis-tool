package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.stock.dto.PageResult;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.model.StockDailyQuote;
import idv.xchris.twstock.stock.model.StockMaster;

import java.util.List;
import java.util.Map;

public interface StockQueryService {
    Map<String, Object> getStockFullDetail(String stockId, Integer limit);
    List<StockMaster> searchStocks(String keyword);
    PageResult<StockQuoteWithInfoDto> getMarketQuoteByDate(String date, String sort, String dir, Integer page, Integer size);

}
