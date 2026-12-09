package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.fx.client.FxServiceException;
import idv.xchris.twstock.stock.dto.StockPriceFxDto;
import idv.xchris.twstock.stock.service.StockFxService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 個股價格外幣換算 (匯率來自 Foreign_Exchange 匯率微服務)
 */
@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockFxController {

    private final StockFxService stockFxService;

    /**
     * GET /api/stock/detail/2330/price-in?currency=USD[&rateType=spot&side=mid]
     */
    @GetMapping("/detail/{stockId}/price-in")
    public ApiResponse<StockPriceFxDto> priceIn(@PathVariable String stockId,
                                                @RequestParam(defaultValue = "USD") String currency,
                                                @RequestParam(required = false) String rateType,
                                                @RequestParam(required = false) String side) {
        try {
            StockPriceFxDto data = stockFxService.latestCloseIn(stockId, currency, rateType, side);
            return ApiResponse.success(data);
        } catch (FxServiceException e) {
            // 與 TWStock 其他 API 相同：HTTP 200，錯誤碼放在 body 的 status
            return ApiResponse.error(e.getStatus(), e.getMessage());
        }
    }
}
