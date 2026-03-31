package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.common.ApiResponse;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyDto;
import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stockAnalysis")
public class StockAnalysisController {
    @Autowired
    private AdsDailyStockAnalysisService analysisService;

    // /api/stockAnalysis/rssExecuted?targetDate=20260330
    @GetMapping("/rssExecuted")
    public ApiResponse<Map<String,Object>> rssExecuted(
            @RequestParam String targetDate
    ) {
        Map<String,Object> msg = analysisService.rightSideStrategy(targetDate);
        return ApiResponse.success(msg);
    }

    @GetMapping("/getRSS/{targeDate}")
    public ApiResponse<List<StockRightSideStrategyDto>> getRightSideStrategyList(
            @PathVariable String targeDate
    ){
        List<StockRightSideStrategyDto> data = analysisService.getRightSideStrategyList(targeDate);
        return ApiResponse.success(data);
    }

}
