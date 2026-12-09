package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyRequestDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;
import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import idv.xchris.twstock.user.service.UserService;
import idv.xchris.twstock.util.TelegramNotifyApp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;


import java.util.List;
import java.util.Map;

@CrossOrigin(origins = "http://localhost:4200") // 👈 允許你的 Angular 前端存取
@RestController
@RequestMapping("/api/stockAnalysis")
public class StockAnalysisController {
    @Autowired
    private AdsDailyStockAnalysisService analysisService;
    @Autowired
    UserService userService;
    @Autowired
    private TelegramNotifyApp notifyApp;

    // /api/stockAnalysis/rssExecuted?targetDate=20260330
    @GetMapping("/rssExecuted")
    public ApiResponse<Map<String,Object>> rssExecuted(
            @RequestParam String targetDate
    ) {
        Map<String,Object> msg = analysisService.rightSideStrategy(targetDate);
        return ApiResponse.success(msg);
    }

    @GetMapping("/getRSS/{targeDate}")
    public ApiResponse<PageResult<StockRightSideStrategyResponseDto>> getRightSideStrategyList(
            @PathVariable String targeDate,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size
    ){
        PageResult<StockRightSideStrategyResponseDto> data = analysisService.getRightSideStrategyList(targeDate, page, size);
        List<String> sendList = userService.getTelegramIdList();
        // 先暫時關掉telegram
//        if (data != null && !data.isEmpty()) {
//            // 設定每幾筆資料傳送一次訊息
//            int batchSize = 10;
//            for (int i = 0; i < data.size(); i += batchSize) {
//                // 取得子清單
//                List<StockRightSideStrategyResponseDto> batch = data.subList(i, Math.min(i + batchSize, data.size()));
//
//                String msg = TelegramMessageUtils.buildStockDetailedCard(batch);
//                for(String telegramId : sendList) {
//                    notifyApp.sendMessage(telegramId, msg);
//                    try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
//                }
//            }
//        } else {
//            notifyApp.sendMessage("6084552826", "查無 " + targeDate + " 的符合標的。 發送失敗");
//        }
        return ApiResponse.success(data);
    }

    @PostMapping("/searchRRS")
    public ApiResponse<PageResult<StockRightSideStrategyResponseDto>> search(
            @RequestBody StockRightSideStrategyRequestDto params
            ){
        PageResult<StockRightSideStrategyResponseDto> data = analysisService.findRightSideStrategyList(params);
        return ApiResponse.success(data);
    }

}
