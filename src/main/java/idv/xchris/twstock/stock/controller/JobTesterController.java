package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.stock.job.StockJob;
import idv.xchris.twstock.stock.service.StockIndicatorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@CrossOrigin(origins = "http://localhost:4200") // 👈 允許 Angular 前端 (爬蟲與排程管理頁) 存取
@Slf4j
@RestController
@RequestMapping("/api/job")
public class JobTesterController {
    @Autowired
    StockJob stockJob;
    @Autowired
    StockIndicatorService stockIndicatorService;

    @GetMapping("/syncStockAnalysis")
    public void syncStockAnalysis(){
        stockJob.syncStockAnalysis();
        log.info("manually syncStockAnalysis Executed");
    }

    @GetMapping("/autoFetchDailyStock")
    public void autoFetchDailyStock(){
        stockJob.autoFetchDailyStock();
        log.info("manually autoFetchDailyStock Executed");
    }
    // /api/job/syncStockIndicators?targetDate=20261209（不帶日期 = 今天，同排程）
    @GetMapping("/syncStockIndicators")
    public ApiResponse<Map<String, Object>> syncStockIndicators(@RequestParam(required = false) String targetDate) {
        if (targetDate == null || targetDate.isBlank()) {
            stockJob.syncStockIndicators();
            log.info("manually syncStockIndicators Executed");
            return ApiResponse.success(Map.of("status", "triggered"));
        }
        return ApiResponse.success(stockIndicatorService.calculateDaily(targetDate));
    }

    // /api/job/backfillIndicators?fromDate=20260101&toDate=20261209
    @GetMapping("/backfillIndicators")
    public ApiResponse<Map<String, Object>> backfillIndicators(@RequestParam String fromDate,
                                                              @RequestParam String toDate) {
        log.info("manually backfillIndicators {} ~ {}", fromDate, toDate);
        return ApiResponse.success(stockIndicatorService.backfill(fromDate, toDate));
    }

    @GetMapping("/refreshLatestTradeDateCache")
    public void refreshLatestTradeDateCache(){
        stockJob.refreshLatestTradeDateCache();
        log.info("manually refreshLatestTradeDateCache Executed");
    }


}
