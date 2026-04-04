package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.model.StockDailyQuote;

import java.util.List;

public interface StockDailyQuoteDao {
    List<StockDailyQuote> getHistoryQuotes(String stockId, Integer limit);
    long countQuotesByDate(String date);
    List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date, String sort, String dir);
    List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date);
}
