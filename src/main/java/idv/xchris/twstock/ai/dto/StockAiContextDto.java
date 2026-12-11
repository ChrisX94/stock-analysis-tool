package idv.xchris.twstock.ai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 送給 LLM 的單檔分析資料。
 * NON_NULL：沒有資料的欄位不送，避免模型對 null 臆測，也省 token。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockAiContextDto {

    // ── 基本資料（StockQueryService.getStockFullDetail）
    private String stockId;
    private String stockName;
    private String industry;
    private LocalDate tradeDate;

    // ── 今日行情與訊號（ads_daily_stock_analysis）
    private BigDecimal close;
    private BigDecimal changePct;       // 漲跌幅 %
    private BigDecimal amplitudePct;    // 震幅 %
    private Long volumeLots;            // 成交張數（股數 / 1000）
    private BigDecimal volChangePct;    // 量變化 %
    private BigDecimal peRatio;         // 本益比
    private String signal;              // 你的價量訊號（中文描述）

    // ── 趨勢（Indicators 由近 60 日行情計算）
    private BigDecimal ma5;
    private BigDecimal ma20;
    private BigDecimal ma60;
    private BigDecimal closeVsMa20Pct;  // 收盤相對 MA20 乖離 %
    private BigDecimal high20d;
    private BigDecimal low20d;
    private BigDecimal posIn20dRangePct;// 收盤在 20 日高低區間的位置 %（0=最低、100=最高）
    private BigDecimal volVsAvg5;       // 今日量 / 前 5 日均量
    private BigDecimal return5dPct;
    private BigDecimal return20dPct;
    private Integer upDaysStreak;       // 連漲天數（負數 = 連跌）

    // ── 動能（stock_daily_indicators，Python 計算）
    //    附上前一日數值，模型才能判斷「交叉」「翻正」「擴大/縮小」，不必自己臆測趨勢
    private BigDecimal rsi14;
    private BigDecimal rsi14Prev;
    private BigDecimal k9;
    private BigDecimal d9;
    private BigDecimal k9Prev;
    private BigDecimal d9Prev;
    private BigDecimal macdHist;        // MACD 柱狀體（DIF - DEA）
    private BigDecimal macdHistPrev;
    // 以下由程式比較今日/前一日產生（Indicators），模型只轉述，不自行判斷交叉與變化
    private String rsiDirection;        // 上升 / 下降 / 持平
    private String rsiZone;             // 超買 / 超賣 / 中性
    private String kdPosition;          // K>D / K<D / K=D
    private String kdZone;              // 高檔 / 低檔 / 中間區
    private String kdCross;             // 黃金交叉 / 死亡交叉；沒有交叉則不送
    private String macdHistTrend;       // 翻紅 / 翻綠 / 紅柱擴大 / 紅柱縮小 / 綠柱擴大 / 綠柱縮小 / 持平

    // ── 籌碼（依你資料庫的法人 / 融資券表填入，見第 8.4 節）
    private Integer foreignNet5dLots;   // 外資近 5 日買賣超合計（張）
    private Integer trustNet5dLots;     // 投信近 5 日買賣超合計（張）
    private Integer dealerNet5dLots;    // 自營商近 5 日買賣超合計（張）
    private Integer foreignBuyStreak;   // 外資連買天數（負數 = 連賣）
    private Integer marginChange5dLots; // 融資餘額 5 日增減（張）
    private Integer shortChange5dLots;  // 融券餘額 5 日增減（張）

    // ── 大盤（MarketContextDao）
    private BigDecimal taiexChangePct;
    private Integer upCount;
    private Integer downCount;
    private Integer upLimitCount;
    private Integer downLimitCount;

    // ── 近期序列（精簡陣列格式省 token）
    /** 近 10 日 [MM-dd, 收盤, 漲跌%, 張數]，新 → 舊 */
    private List<List<Object>> recent10d;
    /** 近 30 日出現過的訊號，例："12-03 高週轉率" */
    private List<String> signalHistory;
}