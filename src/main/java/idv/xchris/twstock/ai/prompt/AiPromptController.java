package idv.xchris.twstock.ai.prompt;

import idv.xchris.twstock.ai.prompt.dto.AiPromptDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewRequestDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptPreviewResponseDto;
import idv.xchris.twstock.ai.prompt.dto.AiPromptSaveRequestDto;
import idv.xchris.twstock.ai.service.StockAiAnalyzeService;
import idv.xchris.twstock.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AI prompt 管理（前端管理頁用）
 * ⚠️ 修改 prompt 會影響所有使用者的分析結果，上線前請限制只有管理者能呼叫。
 */
@CrossOrigin(origins = "http://localhost:4200")
@RestController
@RequestMapping("/api/aiPrompt")
@RequiredArgsConstructor
public class AiPromptController {

    private final AiPromptService promptService;
    private final StockAiAnalyzeService aiService;   // 試跑數據從資料庫產生（與正式分析同一套 buildContext）

    private static final String DEFAULT_PREVIEW_STOCK = "2330";
    private static final int PREVIEW_SCREEN_LIMIT = 20;

    /** 各 key 目前生效的版本  GET /api/aiPrompt */
    @GetMapping
    public ApiResponse<List<AiPromptDto>> listActive() {
        return ApiResponse.success(promptService.listActive());
    }

    /** 歷史版本  GET /api/aiPrompt/ANALYZE/versions */
    @GetMapping("/{key}/versions")
    public ApiResponse<List<AiPromptDto>> versions(@PathVariable String key) {
        return ApiResponse.success(promptService.listVersions(PromptKey.from(key)));
    }

    /** 預設內容（還原預設用）  GET /api/aiPrompt/ANALYZE/default */
    @GetMapping("/{key}/default")
    public ApiResponse<AiPromptDto> defaultContent(@PathVariable String key) {
        return ApiResponse.success(promptService.getDefault(PromptKey.from(key)));
    }

    /** 儲存為新版本並生效  PUT /api/aiPrompt/ANALYZE */
    @PutMapping("/{key}")
    public ApiResponse<AiPromptDto> save(@PathVariable String key,
                                         @RequestBody AiPromptSaveRequestDto request) {
        return ApiResponse.success(promptService.save(PromptKey.from(key), request));
    }

    /** 切換到指定版本  POST /api/aiPrompt/ANALYZE/activate/2 */
    @PostMapping("/{key}/activate/{version}")
    public ApiResponse<AiPromptDto> activate(@PathVariable String key, @PathVariable int version) {
        return ApiResponse.success(promptService.activate(PromptKey.from(key), version));
    }

    /**
     * 試跑（不儲存）  POST /api/aiPrompt/ANALYZE/preview
     * 沒給 userMessage 時，依 stockId / targetDate 從資料庫產生（與正式分析送出的數據完全相同）
     */
    @PostMapping("/{key}/preview")
    public ApiResponse<AiPromptPreviewResponseDto> preview(@PathVariable String key,
                                                          @RequestBody(required = false) AiPromptPreviewRequestDto request) {
        PromptKey k = PromptKey.from(key);
        AiPromptPreviewRequestDto req = request == null ? new AiPromptPreviewRequestDto() : request;
        if (req.getUserMessage() == null || req.getUserMessage().isBlank()) {
            req.setUserMessage(switch (k) {
                case ANALYZE -> aiService.buildAnalyzeInput(
                        isBlank(req.getStockId()) ? DEFAULT_PREVIEW_STOCK : req.getStockId().trim(), req.getTargetDate());
                case SCREEN -> {
                    String input = aiService.buildScreenInput(req.getTargetDate(), PREVIEW_SCREEN_LIMIT);
                    if (input == null) throw new IllegalArgumentException("該日沒有價量訊號股票，無法試跑初篩");
                    yield input;
                }
            });
        }
        return ApiResponse.success(promptService.preview(k, req));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
