package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.stock.model.StockDailyIndicator;
import idv.xchris.twstock.stock.service.StockIndicatorService;
import idv.xchris.twstock.stock.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/stockIndicator")
@RequiredArgsConstructor
public class StockIndicatorController {

    private final StockIndicatorService indicatorService;
    private final StockQueryService stockQueryService;

    /**
     * 單檔近 N 日技術指標（新 → 舊），前端畫均線 / RSI / KD / MACD 用
     * /api/stockIndicator/2330?endDate=20261209&limit=60
     */
    @GetMapping("/{stockId}")
    public ApiResponse<List<StockDailyIndicator>> history(@PathVariable String stockId,
                                                         @RequestParam(required = false) String endDate,
                                                         @RequestParam(defaultValue = "60") int limit) {
        String date = (endDate == null || endDate.isBlank()) ? stockQueryService.getLatestTradeDate() : endDate;
        return ApiResponse.success(indicatorService.findHistory(stockId, date, Math.min(Math.max(limit, 1), 250)));
    }
}
