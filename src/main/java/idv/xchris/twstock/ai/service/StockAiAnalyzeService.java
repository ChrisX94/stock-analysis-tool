package idv.xchris.twstock.ai.service;


import idv.xchris.twstock.ai.client.LlmProvider;
import idv.xchris.twstock.ai.dto.StockAiAnalysisResponseDto;
import idv.xchris.twstock.ai.dto.StockAiContextDto;
import idv.xchris.twstock.ai.dto.StockAiScreenItemDto;

import java.util.List;

public interface StockAiAnalyzeService {
    /** 單檔分析；provider 為 null 時用 llm.default-provider */
    StockAiAnalysisResponseDto analyze (String stockId, String targetDate, LlmProvider provider);
    /** 只組資料、不呼叫模型（開發時檢查送出的 JSON 用） */
    StockAiContextDto buildContext (String stockId, String targetDate);
    /** 同一檔同時丟給所有已啟用的模型比較 */
    List<StockAiAnalysisResponseDto> compare (String stockId, String targetDate);
    /** 批次初篩：當日有價量訊號的股票，用地端模型打分，依分數排序 */
    List<StockAiScreenItemDto> screen(String targetDate, int limit);

    /** 單檔分析實際送給模型的 user message（prompt 試跑也用這個，數據來自資料庫） */
    String buildAnalyzeInput(String stockId, String targetDate);

    /** 批次初篩實際送給模型的 user message；當日沒有候選股時回 null */
    String buildScreenInput(String targetDate, int limit);

}
