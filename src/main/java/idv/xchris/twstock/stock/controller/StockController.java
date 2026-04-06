package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.model.StockMaster;
import idv.xchris.twstock.stock.service.StockQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stock")
public class StockController {
    @Autowired
    private StockQueryService stockQueryService;

    // get all TWSE list
    @GetMapping("/twse")
    public ApiResponse<PageResult<StockMaster>> search(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size
            ) {
        PageResult<StockMaster> data = stockQueryService.allTWSEStockList(page, size);
        return ApiResponse.success(data);
    }

    // 個股詳情：/api/v1/stocks/2330/detail?limit=5
    @GetMapping("/{stockId}/detail")
    public ApiResponse< Map<String, Object>> getDetail(
            @PathVariable String stockId,
            @RequestParam(defaultValue = "5") int limit // 5 day as default
    ) {
        Map<String, Object> map = stockQueryService.getStockFullDetail(stockId, limit);
        return ApiResponse.success(map);
    }


    @GetMapping("/Quotes/{date}")
    public ApiResponse<PageResult<StockQuoteWithInfoDto>> getQuotesByDate2(
            @PathVariable String date,
            @RequestParam(defaultValue = "vol") String sort,
            @RequestParam(defaultValue = "descending") String dir,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size) {

        // 基本合法性檢查
        if (page < 1) page = 1;
        if (size > 100) size = 100; // 防止有人惡意傳 size=9999 操壞資料庫
        // 呼叫 Service 取得封裝好的分頁結果
        PageResult<StockQuoteWithInfoDto> result = stockQueryService.getMarketQuoteByDateWithCache(date, sort, dir, page, size);
        return ApiResponse.success(result);
    }
}
