package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockDetailResponseDto;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.dto.StockSearchRequestDto;
import idv.xchris.twstock.stock.model.StockMaster;
import idv.xchris.twstock.stock.service.StockQueryService;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@CrossOrigin(origins = "http://localhost:4200") // 👈 允許你的 Angular 前端存取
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
    @GetMapping("/detail/{stockId}")
    public ApiResponse<StockDetailResponseDto> getDetail(
            @PathVariable String stockId,
            @RequestParam(defaultValue = "5") int limit // 5 day as default
    ) {
        StockDetailResponseDto data = stockQueryService.getStockFullDetail(stockId, limit);
        return ApiResponse.success(data);
    }


    @GetMapping("/quotes/{date}")
    public ApiResponse<PageResult<StockQuoteWithInfoDto>> getQuotesByDate(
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
    /**
     * 進階複合查詢 API
     * 支援價格、成交量、本益比等多重篩選
     */
    @PostMapping("/search")
    public ApiResponse<PageResult<StockQuoteWithInfoDto>> advanceSearch(
            @Valid @RequestBody StockSearchRequestDto request // @Valid 會自動檢查 DTO 裡的 @Min, @Pattern
    ) {
        if ((request.getTradeDate() == null || request.getTradeDate().isBlank()) &&
                (request.getKeyword() == null || request.getKeyword().isBlank())) {
            return ApiResponse.error(400, "請至少輸入「交易日期」或「股票代碼/名稱」");
        }
        PageResult<StockQuoteWithInfoDto> result = stockQueryService.advanceSearchQuery(request);
        return ApiResponse.success(result);
    }

    /**
     * 取得最近的交易日
     */
    @GetMapping("latestTradeDate")
    public ApiResponse<String> getLatestTradeDate(){
        String latestTradeDate = stockQueryService.getLatestTradeDate();
        return ApiResponse.success(latestTradeDate);
    }

}
