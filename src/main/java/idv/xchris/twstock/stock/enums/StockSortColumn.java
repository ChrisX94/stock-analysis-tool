package idv.xchris.twstock.stock.enums;

import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import lombok.Getter;

@Getter
public enum StockSortColumn {
    ID("id", "stock_id", StockQuoteWithInfoDto::getStockId),
    VOLUME("volume", "trade_volume", StockQuoteWithInfoDto::getTradeVolume),
    COUNT("count", "transaction_count", StockQuoteWithInfoDto::getTransactionCount),
    VALUE("value", "trade_value", StockQuoteWithInfoDto::getTradeValue),
    OPEN("open", "open_price", StockQuoteWithInfoDto::getOpenPrice),
    HIGH("high", "high_price", StockQuoteWithInfoDto::getHighPrice),
    LOW("low", "low_price", StockQuoteWithInfoDto::getLowPrice),
    CLOSE("close", "close_price", StockQuoteWithInfoDto::getClosePrice),
    CHANGE("change", "price_change", StockQuoteWithInfoDto::getPriceChange),
    PE("pe", "pe_ratio", StockQuoteWithInfoDto::getPeRatio);

    private final String alias;       // 前端傳進來的字串
    private final String dbColumn;    // 資料庫實際的欄位名
    // 💡 關鍵：告訴 Java 怎麼從 DTO 拿值來比較
    private final java.util.function.Function<StockQuoteWithInfoDto, Comparable> extractor;

    StockSortColumn(String alias, String dbColumn, java.util.function.Function<StockQuoteWithInfoDto, Comparable> extractor) {
        this.alias = alias;
        this.dbColumn = dbColumn;
        this.extractor = extractor;
    }

    // 關鍵優化：快速找尋匹配的 Enum，找不到就回傳預設值
    public static String fromAlias(String text) {
        for (StockSortColumn col : StockSortColumn.values()) {
            if (col.alias.equalsIgnoreCase(text)) {
                return col.getDbColumn();
            }
        }
        return VOLUME.getDbColumn(); // 預設排序
    }
    public static StockSortColumn of(String alias) {
        for (StockSortColumn col : StockSortColumn.values()) {
            if (col.alias.equalsIgnoreCase(alias)) return col;
        }
        return VOLUME; // 預設
    }
}