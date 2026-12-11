package idv.xchris.twstock.ai.util;

import idv.xchris.twstock.stock.dto.StockHistoryResponseDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 以「新 → 舊」排序的歷史行情計算技術指標。
 * 資料不足時回傳 null（搭配 @JsonInclude(NON_NULL) 就不會送給模型）。
 */
public final class Indicators {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Indicators() {}

    /** n 日均價 */
    public static BigDecimal ma(List<StockHistoryResponseDto> h, int n) {
        if (h.size() < n) return null;
        List<BigDecimal> closes = h.subList(0, n).stream()
                .map(StockHistoryResponseDto::getClosePrice).toList();
        if (closes.contains(null)) return null;   // 停牌等無收盤價的日子，不硬算
        return closes.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
    }

    /** n 日最高價 */
    public static BigDecimal high(List<StockHistoryResponseDto> h, int n) {
        return h.stream().limit(n).map(StockHistoryResponseDto::getHighPrice)
                .filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null);
    }

    /** n 日最低價 */
    public static BigDecimal low(List<StockHistoryResponseDto> h, int n) {
        return h.stream().limit(n).map(StockHistoryResponseDto::getLowPrice)
                .filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null);
    }

    /** n 日報酬率 %：(今日收盤 / n 日前收盤 - 1) * 100 */
    public static BigDecimal returnPct(List<StockHistoryResponseDto> h, int n) {
        if (h.size() <= n) return null;
        BigDecimal now = h.get(0).getClosePrice();
        BigDecimal before = h.get(n).getClosePrice();
        if (now == null || before == null || before.signum() == 0) return null;
        return now.subtract(before).multiply(HUNDRED).divide(before, 2, RoundingMode.HALF_UP);
    }

    /** 今日量 / 前 n 日均量（不含今日） */
    public static BigDecimal volVsAvg(List<StockHistoryResponseDto> h, int n) {
        if (h.size() <= n || h.get(0).getTradeVolume() == null) return null;
        double avg = h.subList(1, n + 1).stream()
                .map(StockHistoryResponseDto::getTradeVolume)
                .filter(Objects::nonNull)
                .mapToLong(Long::longValue).average().orElse(0);
        if (avg == 0) return null;
        return BigDecimal.valueOf(h.get(0).getTradeVolume() / avg).setScale(2, RoundingMode.HALF_UP);
    }

    /** 相對某價位的乖離 % */
    public static BigDecimal pctDiff(BigDecimal value, BigDecimal base) {
        if (value == null || base == null || base.signum() == 0) return null;
        return value.subtract(base).multiply(HUNDRED).divide(base, 2, RoundingMode.HALF_UP);
    }

    /** 收盤在 [low, high] 區間的位置 % */
    public static BigDecimal posInRange(BigDecimal close, BigDecimal low, BigDecimal high) {
        if (close == null || low == null || high == null) return null;
        BigDecimal range = high.subtract(low);
        if (range.signum() == 0) return null;
        return close.subtract(low).multiply(HUNDRED).divide(range, 0, RoundingMode.HALF_UP);
    }

    /** 連漲（正）/ 連跌（負）天數；今日平盤或無資料回 0（建議 buildContext 遇 0 時不送，避免模型誤讀成「連續平盤」） */
    public static Integer streak(List<StockHistoryResponseDto> h) {
        int count = 0;
        Integer dir = null;
        for (StockHistoryResponseDto d : h) {
            if (d.getPriceChange() == null || d.getPriceChange().signum() == 0) break;
            int s = d.getPriceChange().signum();
            if (dir == null) dir = s;
            if (s != dir) break;
            count++;
        }
        return dir == null ? 0 : count * dir;
    }

    /** 單日漲跌幅 %：漲跌 / 昨收 * 100（昨收 = 收盤 - 漲跌） */
    public static BigDecimal changePct(StockHistoryResponseDto d) {
        if (d.getClosePrice() == null || d.getPriceChange() == null) return null;
        BigDecimal prev = d.getClosePrice().subtract(d.getPriceChange());
        if (prev.signum() == 0) return null;
        return d.getPriceChange().multiply(HUNDRED).divide(prev, 2, RoundingMode.HALF_UP);
    }

    /** 近 n 日精簡序列 [MM-dd, 收盤, 漲跌%, 張數] */
    public static List<List<Object>> recent(List<StockHistoryResponseDto> h, int n) {
        return h.stream().limit(n).map(d -> List.<Object>of(
                d.getTradeDate().toString().substring(5),
                d.getClosePrice(),
                Objects.requireNonNullElse(changePct(d), BigDecimal.ZERO),
                d.getTradeVolume() == null ? 0 : d.getTradeVolume() / 1000
        )).toList();
    }

    // ───────────────── 需要「比大小」的判斷：在程式算好，不交給模型 ─────────────────
    // 實測 30B 地端模型即使 prompt 寫清楚規則，仍會把「兩天都 K<D」判成死亡交叉。
    // 這類結論由程式產生文字旗標，模型只負責轉述與解讀；沒有旗標 = 沒有發生。

    /** KD 目前位置："K>D" / "K<D" / "K=D"；任一值缺少回 null */
    public static String kdPosition(BigDecimal k, BigDecimal d) {
        if (k == null || d == null) return null;
        int c = k.compareTo(d);
        return c > 0 ? "K>D" : c < 0 ? "K<D" : "K=D";
    }

    /**
     * KD 交叉（今日 vs 前一日）
     * 黃金交叉：前一日 K≤D 且今日 K>D；死亡交叉：前一日 K≥D 且今日 K<D；
     * 沒有交叉或資料不足回 null（搭配 NON_NULL 不送給模型）
     */
    public static String kdCross(BigDecimal k, BigDecimal d, BigDecimal kPrev, BigDecimal dPrev) {
        if (k == null || d == null || kPrev == null || dPrev == null) return null;
        int today = k.compareTo(d);
        int prev = kPrev.compareTo(dPrev);
        if (prev <= 0 && today > 0) return "黃金交叉";
        if (prev >= 0 && today < 0) return "死亡交叉";
        return null;
    }

    /**
     * MACD 柱狀體變化（今日 vs 前一日）
     * 翻紅（負→正）、翻綠（正→負）、紅柱擴大 / 紅柱縮小、綠柱擴大 / 綠柱縮小、持平；資料不足回 null
     */
    public static String macdHistTrend(BigDecimal hist, BigDecimal histPrev) {
        if (hist == null || histPrev == null) return null;
        int now = hist.signum();
        int prev = histPrev.signum();
        if (prev <= 0 && now > 0) return "翻紅（由負轉正）";
        if (prev >= 0 && now < 0) return "翻綠（由正轉負）";
        int c = hist.abs().compareTo(histPrev.abs());
        if (c == 0) return "持平";
        if (now > 0) return c > 0 ? "紅柱擴大" : "紅柱縮小";
        if (now < 0) return c > 0 ? "綠柱擴大" : "綠柱縮小";
        return "持平";   // 兩天都是 0
    }

    /** KD 區間：K>80 高檔、K<20 低檔、其餘 中間區；資料不足回 null */
    public static String kdZone(BigDecimal k) {
        if (k == null) return null;
        if (k.compareTo(BigDecimal.valueOf(80)) > 0) return "高檔";
        if (k.compareTo(BigDecimal.valueOf(20)) < 0) return "低檔";
        return "中間區";
    }

    /** RSI 區間：>70 超買、<30 超賣、其餘 中性；資料不足回 null */
    public static String rsiZone(BigDecimal rsi) {
        if (rsi == null) return null;
        if (rsi.compareTo(BigDecimal.valueOf(70)) > 0) return "超買";
        if (rsi.compareTo(BigDecimal.valueOf(30)) < 0) return "超賣";
        return "中性";
    }

    /** 今日相對前一日的方向："上升" / "下降" / "持平"；資料不足回 null（用於 RSI） */
    public static String direction(BigDecimal now, BigDecimal prev) {
        if (now == null || prev == null) return null;
        int c = now.compareTo(prev);
        return c > 0 ? "上升" : c < 0 ? "下降" : "持平";
    }
}
