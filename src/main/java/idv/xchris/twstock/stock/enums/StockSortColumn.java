package idv.xchris.twstock.stock.enums;

import lombok.Getter;

@Getter
public enum StockSortColumn {
    ID("id", "stock_id"),
    VOLUME("volume", "trade_volume"),
    COUNT("count", "transaction_count"),
    VALUE("value", "trade_value"),
    OPEN("open", "open_price"),
    HIGH("high", "high_price"),
    LOW("low", "low_price"),
    CLOSE("close", "close_price"),
    CHANGE("change", "price_change"),
    PE("pe", "pe_ratio");

    private final String alias;       // 前端傳進來的字串
    private final String dbColumn;    // 資料庫實際的欄位名

    StockSortColumn(String alias, String dbColumn) {
        this.alias = alias;
        this.dbColumn = dbColumn;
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
}