package idv.xchris.twstock.ai.service;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import idv.xchris.twstock.ai.client.LlmClient;
import idv.xchris.twstock.ai.client.LlmProvider;
import idv.xchris.twstock.ai.client.LlmResult;
import idv.xchris.twstock.ai.client.LlmServiceException;
import idv.xchris.twstock.ai.config.LlmProperties;
import idv.xchris.twstock.ai.dto.StockAiAnalysisResponseDto;
import idv.xchris.twstock.ai.dto.StockAiContextDto;
import idv.xchris.twstock.ai.dto.StockAiResultDto;
import idv.xchris.twstock.ai.dto.StockAiScreenItemDto;
import idv.xchris.twstock.ai.prompt.AiPromptService;
import idv.xchris.twstock.ai.prompt.PromptKey;
import idv.xchris.twstock.ai.prompt.ResolvedPrompt;
import idv.xchris.twstock.ai.util.Indicators;
import idv.xchris.twstock.stock.dao.AdsDailyStockAnalysisDao;
import idv.xchris.twstock.stock.dao.StockIndicatorDao;
import idv.xchris.twstock.stock.dto.StockDetailResponseDto;
import idv.xchris.twstock.stock.dto.StockHistoryResponseDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyRequestDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;
import idv.xchris.twstock.stock.model.StockDailyIndicator;
import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import idv.xchris.twstock.stock.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import java.math.BigDecimal;
import java.util.stream.Collectors;


@Slf4j
@Service
@RequiredArgsConstructor
public class StockAiAnalyzeServiceImpl implements StockAiAnalyzeService {
    /**
     * Spring Boot 4 預設是 Jackson 3（tools.jackson），容器裡不一定有 Jackson 2 的 ObjectMapper bean，
     * 這裡自己建一個（pom 已有 jackson-databind 與 jsr310）。
     */
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .findAndRegisterModules()                                   // 支援 LocalDate
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)    // LocalDate 輸出 "2026-12-10"
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final int HISTORY_DAYS = 60;
    private static final String ANALYZE_INPUT_PREFIX = "以下是已計算好的數據（JSON）：\n";

    @Autowired
    StockQueryService stockQueryService;
    @Autowired
    AdsDailyStockAnalysisService adsdService;
    @Autowired
    AdsDailyStockAnalysisDao asadDao;
    @Autowired
    StockIndicatorDao indicatorDao;
    @Autowired
    LlmClient llmClient;
    @Autowired
    LlmProperties llmProperties;
    @Autowired
    AiPromptService aiPromptService;

    // =====================================================================
    // 單檔分析
    // =====================================================================
    @Override
    public StockAiAnalysisResponseDto analyze(String stockId, String targetDate, LlmProvider provider){
        LlmProvider p = provider != null ? provider : llmProperties.defaultProvider();
        StockAiContextDto ctx = buildContext(stockId, targetDate);
        String userPrompt = ANALYZE_INPUT_PREFIX + toJson(ctx);
        ResolvedPrompt prompt = aiPromptService.resolve(PromptKey.ANALYZE);
        log.debug("AI context: {}", userPrompt);
        // 呼叫模型；地端失敗時改走 fallback provider
        boolean fallback = false;
        LlmResult r;
        try{
            r = llmClient.chat(p,prompt.getSystemPrompt(), userPrompt, true);
        }catch (LlmServiceException e){
            LlmProvider fb = llmProperties.fallbackProvider();
            if(p != LlmProvider.LOCAL || fb == null || !llmClient.isEnabled(fb)) throw e;
            log.warn("Local model is failed '{}' , using '{}' instead.", e.getMessage(), fb);
            r = llmClient.chat(fb, prompt.getSystemPrompt(), userPrompt, true);
            fallback = true;
        }
        return toResponse(ctx, r, prompt, fallback);
    }
    // =====================================================================
    // 多模型比較（平行呼叫）
    // =====================================================================
    @Override
    public List<StockAiAnalysisResponseDto> compare(String stockId, String targetDate) {
        // 資料與 prompt 在「請求執行緒」準備好，平行的部分只呼叫模型：
        // 1. 會讀 Redis 快取的程式（getStockFullDetail、resolve）不能放進 ForkJoinPool 執行緒，
        //    DevTools 下該執行緒的 ClassLoader 不同 → ClassCastException（XxxDto cannot be cast to XxxDto）
        // 2. 資料只組一次，不必每家各查一次 DB
        // 3. 不走 fallback：比較時每家各自回答，避免 LOCAL 失敗後多出一份重複的 GEMINI
        StockAiContextDto ctx = buildContext(stockId, targetDate);   // 查無股票 → 400
        String userPrompt = ANALYZE_INPUT_PREFIX + toJson(ctx);
        ResolvedPrompt prompt = aiPromptService.resolve(PromptKey.ANALYZE);

        List<LlmProvider> providers = Arrays.stream(LlmProvider.values()).filter(llmClient::isEnabled).toList();
        List<CompletableFuture<LlmResult>> futures = providers.stream()
                .map(p -> CompletableFuture.supplyAsync(() -> llmClient.chat(p, prompt.getSystemPrompt(), userPrompt, true)))
                .toList();

        List<StockAiAnalysisResponseDto> results = new ArrayList<>();
        for (int i = 0; i < futures.size(); i++) {
            try {
                results.add(toResponse(ctx, futures.get(i).join(), prompt, false));
            } catch (Exception e) {
                log.warn("⚠️ compare：{} 失敗: {}", providers.get(i), e.getMessage());
            }
        }
        return results;
    }

    /** 模型回應 → API 回應（analyze 與 compare 共用） */
    private StockAiAnalysisResponseDto toResponse(StockAiContextDto ctx, LlmResult r, ResolvedPrompt prompt, boolean fallback) {
        StockAiResultDto result = parse(r.content(), StockAiResultDto.class);
        return StockAiAnalysisResponseDto.builder()
                .stockId(ctx.getStockId())
                .stockName(ctx.getStockName())
                .tradeDate(ctx.getTradeDate())
                .result(result != null ? result : new StockAiResultDto(null, null, List.of(), List.of(), r.content()))
                .parseError(result == null)
                .provider(r.provider().name())
                .model(r.model())
                .latencyMs(r.latencyMs())
                .promptTokens(r.promptTokens())
                .completionTokens(r.completionTokens())
                .fallback(fallback)
                .promptVersion(prompt.getVersion())
                .build();
    }

    // =====================================================================
    // 批次初篩（地端）
    // =====================================================================
    @Override
    public List<StockAiScreenItemDto> screen(String targetDate, int limit) {
        String input = buildScreenInput(targetDate, limit);
        if (input == null) return List.of();

        LlmResult r = llmClient.chat(LlmProvider.LOCAL,
                aiPromptService.resolve(PromptKey.SCREEN).getSystemPrompt(), input, true);

        try {
            JsonNode results = MAPPER.readTree(stripCodeFence(r.content())).path("results");
            List<StockAiScreenItemDto> items = new ArrayList<>(
                    Arrays.asList(MAPPER.treeToValue(results, StockAiScreenItemDto[].class)));
            items.removeIf(i -> i.getScore() == null);
            items.sort(Comparator.comparing(StockAiScreenItemDto::getScore).reversed());
            return items;
        } catch (Exception e) {
            log.warn("⚠️ 初篩結果非合法 JSON: {}", r.content());
            throw new LlmServiceException("模型初篩結果解析失敗", e);
        }
    }
    // =====================================================================
    // 組資料
    // =====================================================================
    @Override
    public String buildAnalyzeInput(String stockId, String targetDate) {
        return ANALYZE_INPUT_PREFIX + toJson(buildContext(stockId, targetDate));
    }

    @Override
    public String buildScreenInput(String targetDate, int limit) {
        String date = resolveDate(targetDate);

        // 沿用：當日有價量訊號的股票
        List<StockRightSideStrategyResponseDto> candidates =
                adsdService.getRightSideStrategyList(date, 1, limit).getContent();
        if (candidates == null || candidates.isEmpty()) return null;

        // 每檔一行精簡資料，省 token
        String lines = candidates.stream()
                .map(c -> String.join(",",
                        c.getStockId(), c.getStockName(), String.valueOf(c.getIndustry()),
                        "收盤" + c.getClosePrice(),
                        "漲跌%" + toPct(c.getChangePercent()),
                        "震幅%" + toPct(c.getAmplitude()),
                        "張數" + (c.getVolumeQty() == null ? "?" : c.getVolumeQty() / 1000),
                        "量變化%" + toPct(c.getVolChangePercent()),
                        "訊號:" + c.getSignalType()))
                .collect(Collectors.joining("\n"));
        return "交易日 " + date + "：\n" + lines;
    }

    @Override
    public StockAiContextDto buildContext(String stockId, String targetDate) {
        String date = resolveDate(targetDate);

        // 1. 基本資料 + 近 60 日行情（截至 date；查無股票時丟 IllegalArgumentException → 400）
        StockDetailResponseDto detail = stockQueryService.getStockFullDetail(stockId, date, HISTORY_DAYS);
        List<StockHistoryResponseDto> h = detail.getHistory();   // 新 → 舊
        if (h == null || h.isEmpty()) {
            throw new IllegalArgumentException("查無 " + stockId + " 於 " + date + " 以前的行情");
        }
        StockHistoryResponseDto latest = h.get(0);
        // 以「實際最近交易日」查其他表（date 可能是假日）
        String tradeDate = latest.getTradeDate().toString().replace("-", "");

        // 2. 指標表：當天 + 前一日（新 → 舊）
        List<StockDailyIndicator> inds = indicatorDao.findHistory(stockId, tradeDate, 2);
        StockDailyIndicator ind = inds.isEmpty() ? null : inds.get(0);
        StockDailyIndicator prev = inds.size() < 2 ? null : inds.get(1);
        if (ind != null && !ind.getTradeDate().equals(latest.getTradeDate())) {
            ind = null;     // 指標表還沒算到這一天 → 改用 Java 即時算
            prev = null;
        }

        // 3. 今日價量訊號（關鍵字查詢要再用 equals 過濾，避免 233 比對到 2330）
        StockRightSideStrategyRequestDto req = StockRightSideStrategyRequestDto.builder()
                .tradeDate(tradeDate).stockIdOrStockName(stockId).page(1).size(50).build();
        StockRightSideStrategyResponseDto today = adsdService.findRightSideStrategyList(req)
                .getContent().stream()
                .filter(d -> stockId.equals(d.getStockId()))
                .findFirst().orElse(null);

        // 4. 近 30 日訊號歷史（7.3 節新增的 DAO 方法）
        List<String> signalHistory = asadDao.findSignalHistory(stockId, tradeDate, 30);

        // 5. 趨勢：優先用指標表，沒有再用 Java 算
        BigDecimal ma20 = pick(ind == null ? null : ind.getMa20(), () -> Indicators.ma(h, 20));
        BigDecimal high20 = pick(ind == null ? null : ind.getHigh20d(), () -> Indicators.high(h, 20));
        BigDecimal low20 = pick(ind == null ? null : ind.getLow20d(), () -> Indicators.low(h, 20));
        Integer streak = Indicators.streak(h);

        StockAiContextDto.StockAiContextDtoBuilder b = StockAiContextDto.builder()
                .stockId(detail.getStockId())
                .stockName(detail.getStockName())
                .industry(detail.getCategory())
                .tradeDate(latest.getTradeDate())
                .close(latest.getClosePrice())
                .peRatio(latest.getPeRatio())
                .volumeLots(latest.getTradeVolume() == null ? null : latest.getTradeVolume() / 1000)
                .changePct(Indicators.changePct(latest))
                .ma5(pick(ind == null ? null : ind.getMa5(), () -> Indicators.ma(h, 5)))
                .ma20(ma20)
                .ma60(pick(ind == null ? null : ind.getMa60(), () -> Indicators.ma(h, 60)))
                .closeVsMa20Pct(Indicators.pctDiff(latest.getClosePrice(), ma20))
                .high20d(high20)
                .low20d(low20)
                .posIn20dRangePct(Indicators.posInRange(latest.getClosePrice(), low20, high20))
                .volVsAvg5(Indicators.volVsAvg(h, 5))
                .return5dPct(pick(ind == null ? null : ind.getReturn5dPct(), () -> Indicators.returnPct(h, 5)))
                .return20dPct(pick(ind == null ? null : ind.getReturn20dPct(), () -> Indicators.returnPct(h, 20)))
                .upDaysStreak(streak == 0 ? null : streak)   // 0 不送，模型會誤讀成「連續平盤」
                .recent10d(Indicators.recent(h, 10))
                .signalHistory(signalHistory.isEmpty() ? null : signalHistory);

        // 6. 動能：數值 + 程式算好的旗標（交叉、翻紅綠、高低檔不交給模型判斷）
        if (ind != null) {
            b.rsi14(ind.getRsi14()).k9(ind.getK9()).d9(ind.getD9()).macdHist(ind.getMacdHist())
                    .rsiZone(Indicators.rsiZone(ind.getRsi14()))
                    .kdZone(Indicators.kdZone(ind.getK9()))
                    .kdPosition(Indicators.kdPosition(ind.getK9(), ind.getD9()));
        }
        if (ind != null && prev != null) {
            b.rsi14Prev(prev.getRsi14()).k9Prev(prev.getK9()).d9Prev(prev.getD9()).macdHistPrev(prev.getMacdHist())
                    .rsiDirection(Indicators.direction(ind.getRsi14(), prev.getRsi14()))
                    .kdCross(Indicators.kdCross(ind.getK9(), ind.getD9(), prev.getK9(), prev.getD9()))
                    .macdHistTrend(Indicators.macdHistTrend(ind.getMacdHist(), prev.getMacdHist()));
        }

        // 7. 今日價量訊號（ads_daily_stock_analysis 存的是小數，0.0140 = 1.40%）
        if (today != null) {
            b.changePct(toPct(today.getChangePercent()))
                    .amplitudePct(toPct(today.getAmplitude()))
                    .volChangePct(toPct(today.getVolChangePercent()))
                    .signal(today.getSignalType());
        }

        // 8. 之後補：大盤（6.12，market_indices / market_breadth 目前沒有資料）、籌碼（8.4，尚無資料表）
        //    沒填的欄位因 @JsonInclude(NON_NULL) 不會送出，prompt v3 也禁止模型提及

        return b.build();
    }

    // =====================================================================
    // tools
    // =====================================================================

    private String resolveDate(String targetDate){
        return (targetDate == null || targetDate.isEmpty())
                ? stockQueryService.getLatestTradeDate()
                : targetDate.replace("-", "");
    }
    private static BigDecimal pick(BigDecimal fromTable, Supplier<BigDecimal> fallback){
        return fromTable != null ? fromTable : fallback.get();
    }
    private static BigDecimal toPct(BigDecimal ratio){
        return ratio == null ? null : ratio.movePointRight(2).setScale(2, RoundingMode.HALF_UP);   // 小數 → 百分比：0.0986 → 9.86
    }
    // 解析模型輸出的 JSON；失敗回 null（由呼叫端標示 parseError）
    private static <T> T parse(String content, Class<T> type){
        try{
            return MAPPER.readValue(stripCodeFence(content), type);
        }catch (Exception e){
            log.warn("Failed to parse '{}': {}", content, e.getMessage());
            return null;
        }
    }

    /** Some model return ```json ... ```, remove it in advance */
    private static String stripCodeFence(String s){
        if(s == null){return null;}
        return s.replaceAll("(?s)^\\s*```(?:json)?\\s*|\\s*```\\s*$", "").trim();
    }
    private static String toJson(Object o){
        try{
            return MAPPER.writeValueAsString(o);
        }catch(Exception e) {
            throw new IllegalStateException(e);
        }
    }

}
