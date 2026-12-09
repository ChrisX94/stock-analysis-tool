package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.stock.service.StockCrawlerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
@CrossOrigin(origins = "http://localhost:4200") // 👈 允許 Angular 前端 (爬蟲與排程管理頁) 存取
@Slf4j
@RestController
@RequestMapping("/api/crawler")
public class StockCrawlerController {
    @Autowired
    StockCrawlerService stockCrawlerService;

    private final ExecutorService executor = Executors.newFixedThreadPool(3);

    // 直接透過py去寫入資料庫
    @PostMapping("/updateByPy")
    public ApiResponse<Map<String,Object>> updateByPy(@RequestBody Map<String, String> params) {
        String date = params.get("date");
        Map<String,Object> msg = stockCrawlerService.executeCrawlDirectlyFromPy(date);
        return ApiResponse.success(msg);
    }

    /**
     * 單日更新：確保發送成功
     */
    @GetMapping("/update/{date}")
    public ApiResponse<Map<String,Object>> updateOneDate( @PathVariable String date) {
        try {
            Map<String,Object> msg = stockCrawlerService.executeCrawl(date);
            // 檢查 Service 回傳的 status
            if ("error".equals(msg.get("status"))) {
                return ApiResponse.error(500, (String) msg.get("message"));
            }
            return ApiResponse.success(msg);
        } catch (Exception e) {
            log.error("❌ 更新單日資料失敗: {}", e.getMessage());
            return ApiResponse.error(500, "系統異常：無法派發任務至 Kafka");
        }
    }

    /**
     * 批量更新：只要有一筆派發失敗，就立刻回報
     */
    @PostMapping("/batch-update")
    public ApiResponse<String> batchUpdate(@RequestBody Map<String, String> params) {
        String startStr = params.get("startDate");
        String endStr = params.get("endDate");

        try {
            List<String> dateList = generateDateList(startStr, endStr);

            for (String date : dateList) {
                // 呼叫 Service
                Map<String, Object> result = stockCrawlerService.executeCrawl(date);

                // 檢查 Service 回傳的 Map 內容
                if ("error".equals(result.get("status"))) {
                    // 如果 Service 回傳 error，我們在這裡主動丟出異常
                    throw new RuntimeException((String) result.get("message"));
                }
            }

            return ApiResponse.success("✅ 批量任務已派發至 Kafka，總計 " + dateList.size() + " 個日期。");

        } catch (Exception e) {
            log.error("❌ 批量派發中斷: {}", e.getMessage());
            // 這裡回傳 error，前端 Postman 就會收到 500 或指定的錯誤代碼
            return ApiResponse.error(500, "派發失敗：" + e.getMessage());
        }
    }
    // 輔助方法：產生日期區間並過濾週末
    private List<String> generateDateList(String startStr, String endStr) {
        List<String> dates = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd");
        LocalDate start = LocalDate.parse(startStr, formatter);
        LocalDate end = LocalDate.parse(endStr, formatter);

        while (!start.isAfter(end)) {
            // 只加入週一到週五
            if (start.getDayOfWeek().getValue() < 6) {
                dates.add(start.format(formatter));
            }
            start = start.plusDays(1);
        }
        return dates;
    }

    @GetMapping("/sync-master")
    public ApiResponse<Map<String, Object>> syncStockMaster() {
        Map<String, Object> result = stockCrawlerService.executeSyncMaster();
        return ApiResponse.success(result);
    }

    /**
     * 手動觸發錯誤任務重試
     * 從 error_logs 撈取 status='failed' 的日期並重新發送至 Kafka
     */
    @GetMapping("/retry-failed")
    public ApiResponse<Map<String, Object>> retryFailedTasks() {
        log.info("🚀 [Manual Trigger] 開始手動執行錯誤任務重試程序...");
        try {
            Map<String, Object> result = stockCrawlerService.executeRetryFailedTasks();

            if ("error".equals(result.get("status"))) {
                return ApiResponse.error(500, (String) result.get("message"));
            }

            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("❌ 手動重試失敗: {}", e.getMessage());
            return ApiResponse.error(500, "系統異常：無法執行重試腳本");
        }
    }
}
