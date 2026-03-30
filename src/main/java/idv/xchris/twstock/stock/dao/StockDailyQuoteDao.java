package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.model.StockDailyQuote;

import java.util.List;

public interface StockDailyQuoteDao {
    List<StockDailyQuote> getHistoryQuotes(String stockId, Integer limit);
    List<StockDailyQuote> getMarketQuotesByDate(String date, String sort, String dir,Integer limit, Integer offset);
    long countQuotesByDate(String date);
}
