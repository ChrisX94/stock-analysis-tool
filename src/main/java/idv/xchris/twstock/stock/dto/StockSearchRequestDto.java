package idv.xchris.twstock.stock.dto;

import idv.xchris.twstock.stock.enums.StockSortColumn;
import idv.xchris.twstock.stock.enums.StockSortDir;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 股票進階搜尋請求參數 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockSearchRequestDto {

    // --- 基礎篩選條件 ---
    @Pattern(regexp = "^\\d{8}$", message = "交易日期格式必須為 yyyyMMdd")
    private String tradeDate;

    private String keyword;    // 代碼或名稱
    private String category;   // 產業分類

    // --- 成交量能條件 (量/金額/筆數) ---
    @Min(0) private Long minTradeVolume;
    @Min(0) private Long maxTradeVolume;

    @Min(0) private Integer minTransactionCount;
    @Min(0) private Integer maxTransactionCount;

    @Min(0) private BigDecimal minTradeValue;
    @Min(0) private BigDecimal maxTradeValue;

    // --- 價格條件 ---
    @Min(0) private BigDecimal minClosePrice;
    @Min(0) private BigDecimal maxClosePrice;

    // --- 財務指標 (本益比允許負數，故不加 @Min) ---
    private BigDecimal minPeRatio;
    private BigDecimal maxPeRatio;

    @Builder.Default
    private String sort = StockSortColumn.VOLUME.name();
    @Builder.Default
    private String dir = StockSortDir.DESC.getDbValue();

    // --- 分頁參數 ---
    @Builder.Default
    @Min(value = 1, message = "頁碼不能小於 1")
    private Integer page = 1;

    @Builder.Default
    @Min(value = 1, message = "每頁最少 1 筆")
    @Max(value = 100, message = "每頁最多 100 筆")
    private Integer size = 20;


}