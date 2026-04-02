package idv.xchris.twstock.stock.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum StockTick {
    LEVEL_1(0, 10, 0.01, "10元以下"),
    LEVEL_2(10, 50, 0.05, "10~50元"),
    LEVEL_3(50, 100, 0.1, "50~100元"),
    LEVEL_4(100, 500, 0.5, "100~500元"),
    LEVEL_5(500, 1000, 1.0, "500~1000元"),
    LEVEL_6(1000, Double.MAX_VALUE, 5.0, "1000元以上");

    private final double minPrice;
    private final double maxPrice;
    private final double tickSize;
    private final String description;

    StockTick(double minPrice, double maxPrice, double tickSize, String description) {
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.tickSize = tickSize;
        this.description = description;
    }

    @JsonValue // 回傳 JSON 時顯示 Enum Name (如 LEVEL_3)
    public String getName() {
        return this.name();
    }

    @JsonCreator // 解決你看到的 "" 報錯問題
    public static StockTick fromValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return StockTick.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static double getTickSizeByPrice(double price) {
        for (StockTick level : StockTick.values()) {
            if (price >= level.minPrice && price < level.maxPrice) {
                return level.tickSize;
            }
        }
        return LEVEL_1.tickSize;
    }

    public double getTickSize() {
        return tickSize;
    }
}