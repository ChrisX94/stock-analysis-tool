package idv.xchris.twstock.stock.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.HashMap;
import java.util.Map;

public enum StockSignal {
    PRICE_DOWN_VOL_UP("價跌(-)量增(+) & 高週轉率"),
    PRICE_UP_VOL_DOWN("價增(+)量減(-) & 高週轉率"),
    HIGH_TURNOVER("高週轉率");

    private final String description;

    private static final Map<String, StockSignal> DESCRIPTION_MAP = new HashMap<>();

    static {
        for (StockSignal signal : values()) {
            DESCRIPTION_MAP.put(signal.description, signal);
        }
    }

    StockSignal(String description) {
        this.description = description;
    }

    // 修正點 1: 移除 static，讓 Jackson 輸出 JSON 時顯示中文描述
    @JsonValue
    public String getDescription() {
        return description;
    }

    // 修正點 2: 加上 @JsonCreator，讓 Spring POST 接收時更強大
    @JsonCreator
    public static StockSignal fromDescription(String desc) {
        // 關鍵修正：處理 null、空字串或純空白
        if (desc == null || desc.trim().isEmpty()) {
            return null;
        }

        String trimmedDesc = desc.trim();

        // 1. 先嘗試從描述找 (如: "高週轉率")
        StockSignal signal = DESCRIPTION_MAP.get(trimmedDesc);
        if (signal != null) return signal;

        // 2. 嘗試從 Enum Name 找 (如: "HIGH_TURNOVER")
        try {
            return StockSignal.valueOf(trimmedDesc.toUpperCase()); // 加上 toUpperCase 增加容錯
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    public boolean matches(String desc) {
        return this.description.equals(desc);
    }
}