package idv.xchris.twstock.stock.dto;

import idv.xchris.twstock.stock.enums.StockSignal;
import idv.xchris.twstock.stock.enums.StockTick;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockRightSideStrategyRequestDto {
    private String tradeDate;
    private String stockIdOrStockName;
    private String industry;
    private StockSignal signal;
    private StockTick tickSize;

    @Builder.Default
    private Integer page = 1; // 預設第一頁

    @Builder.Default
    private Integer size = 10; // 預設每頁 10 筆
}
