package idv.xchris.twstock.ai.prompt;

/**
 * Prompt 種類。
 * 每個 key 的 system prompt = 【可編輯】DB / 預設檔內容 + 【鎖定】outputFormat。
 * 輸出格式鎖在程式裡：要與 StockAiResultDto / StockAiScreenItemDto 的欄位一致，前端改了會導致解析失敗。
 */
public enum PromptKey {

    ANALYZE("prompts/analyze.txt", """
            【輸出格式】請只輸出 JSON，不要有其他文字：
            {"trend":"多頭|空頭|盤整","score":0到100的整數,"signals":["重點訊號"],"risks":["風險"],"summary":"50字內總結"}
            score 定義：0 極度偏空、50 中性、100 極度偏多。
            """),

    SCREEN("prompts/screen.txt", """
            【輸出格式】請只輸出 JSON，不要有其他文字：
            {"results":[{"stockId":"代號","score":0到100的整數,"reason":"30字內理由"}]}
            必須涵蓋所有輸入的股票，不可遺漏或新增。
            """);

    private final String defaultResource;
    private final String outputFormat;

    PromptKey(String defaultResource, String outputFormat) {
        this.defaultResource = defaultResource;
        this.outputFormat = outputFormat;
    }

    public String getDefaultResource() {
        return defaultResource;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    /** 不分大小寫（前端傳 analyze / ANALYZE 都可以） */
    public static PromptKey from(String value) {
        if (value != null) {
            for (PromptKey k : values()) {
                if (k.name().equalsIgnoreCase(value.trim())) return k;
            }
        }
        throw new IllegalArgumentException("未知的 prompt key：" + value + "（可用：ANALYZE、SCREEN）");
    }
}
