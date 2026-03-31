package idv.xchris.twstock.stock.enums;

import lombok.Getter;

@Getter
public enum StockSortDir {
    ASC("ascending", "ASC"),
    DESC("descending", "DESC");

    private final String alias;
    private final String dbValue; //

    StockSortDir(String alias, String dbValue) {
        this.alias = alias;
        this.dbValue = dbValue;
    }

    public static String fromAlias(String text) {
        // 💡 增加防呆：如果傳入 null 直接給預設
        if (text == null) return DESC.dbValue;

        for (StockSortDir dir : StockSortDir.values()) {
            if (dir.alias.equalsIgnoreCase(text) || dir.dbValue.equalsIgnoreCase(text)) {
                return dir.getDbValue();
            }
        }
        return DESC.getDbValue();
    }
}