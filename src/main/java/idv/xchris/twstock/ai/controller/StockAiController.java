package idv.xchris.twstock.ai.controller;

import idv.xchris.twstock.ai.client.LlmProvider;
import idv.xchris.twstock.ai.dto.StockAiAnalysisResponseDto;
import idv.xchris.twstock.ai.dto.StockAiContextDto;
import idv.xchris.twstock.ai.dto.StockAiScreenItemDto;
import idv.xchris.twstock.ai.service.StockAiAnalyzeService;
import idv.xchris.twstock.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/stockAi")
@RequiredArgsConstructor
public class StockAiController {

    private final StockAiAnalyzeService aiService;

    /** 單檔分析  GET /api/stockAi/2330?targetDate=20261210&provider=LOCAL */
    @GetMapping("/{stockId}")
    public ApiResponse<StockAiAnalysisResponseDto> analyze(
            @PathVariable String stockId,
            @RequestParam(required = false) String targetDate,
            @RequestParam(required = false) String provider) {
        return ApiResponse.success(aiService.analyze(stockId, targetDate, toProvider(provider)));
    }

    /** 只看要送給模型的資料（不呼叫模型）  GET /api/stockAi/2330/context?targetDate=20261210 */
    @GetMapping("/{stockId}/context")
    public ApiResponse<StockAiContextDto> context(
            @PathVariable String stockId,
            @RequestParam(required = false) String targetDate) {
        return ApiResponse.success(aiService.buildContext(stockId, targetDate));
    }

    /** 多模型比較  GET /api/stockAi/2330/compare?targetDate=20261210 */
    @GetMapping("/{stockId}/compare")
    public ApiResponse<List<StockAiAnalysisResponseDto>> compare(
            @PathVariable String stockId,
            @RequestParam(required = false) String targetDate) {
        return ApiResponse.success(aiService.compare(stockId, targetDate));
    }

    /** 批次初篩  GET /api/stockAi/screen?targetDate=20261210&limit=30 */
    @GetMapping("/screen")
    public ApiResponse<List<StockAiScreenItemDto>> screen(
            @RequestParam(required = false) String targetDate,
            @RequestParam(defaultValue = "30") int limit) {
        return ApiResponse.success(aiService.screen(targetDate, Math.min(limit, 50)));
    }

    /** 不分大小寫；空白 = 用預設 provider；錯誤值 → 400 */
    private static LlmProvider toProvider(String provider) {
        if (provider == null || provider.isBlank()) return null;
        try {
            return LlmProvider.valueOf(provider.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("未知的 provider：" + provider + "（可用：LOCAL、GEMINI、OPENAI）");
        }
    }
}