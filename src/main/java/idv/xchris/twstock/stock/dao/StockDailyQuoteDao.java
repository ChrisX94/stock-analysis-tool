package idv.xchris.twstock.stock.dao;

import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.enums.StockSortColumn;
import idv.xchris.twstock.stock.enums.StockSortDir;
import idv.xchris.twstock.stock.model.StockDailyQuote;

import java.math.BigDecimal;
import java.util.List;

public interface StockDailyQuoteDao {
    List<StockDailyQuote> getHistoryQuotes(String stockId, Integer limit);

    long countQuotesByDate(String date);

    List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date, String sort, String dir);

    List<StockQuoteWithInfoDto> getMarketQuotesByDate(String date);

    List<StockQuoteWithInfoDto> advanceSearchMarketQuotes(
            String tradeDate, String keyWord, String category,
            Long minTradeVolume, Long maxTradeVolume,
            Integer minTransactionCount, Integer maxTransactionCount,
            BigDecimal minTradeValue, BigDecimal maxTradeValue,
            BigDecimal minClosePrice, BigDecimal maxClosePrice,
            BigDecimal minPeRatio, BigDecimal maxPeRatio,
            String sort, String dir);
    String getLatestTradeDate();

}
