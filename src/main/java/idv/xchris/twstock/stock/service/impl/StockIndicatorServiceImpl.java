package idv.xchris.twstock.stock.service.impl;

import idv.xchris.twstock.stock.dao.StockDailyQuoteDao;
import idv.xchris.twstock.stock.dao.StockIndicatorDao;
import idv.xchris.twstock.stock.model.StockDailyIndicator;
import idv.xchris.twstock.stock.service.StockCrawlerService;
import idv.xchris.twstock.stock.service.StockIndicatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class StockIndicatorServiceImpl implements StockIndicatorService {

    private static final Pattern DATE_PATTERN = Pattern.compile("\\d{8}");

    private final StockIndicatorDao indicatorDao;
    private final StockDailyQuoteDao quoteDao;
    private final StockCrawlerService crawlerService;

    @Override
    public Map<String, Object> calculateDaily(String targetDate) {
        validateDate(targetDate);
        if (quoteDao.countQuotesByDate(targetDate) == 0) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "skip");
            result.put("date", targetDate);
            result.put("message", targetDate + " 為休市日或尚未爬取資料，跳過指標計算。");
            return result;
        }
        return run(targetDate, targetDate);
    }

    @Override
    public Map<String, Object> backfill(String fromDate, String toDate) {
        validateDate(fromDate);
        validateDate(toDate);
        if (fromDate.compareTo(toDate) > 0) {
            throw new IllegalArgumentException("起始日 " + fromDate + " 晚於結束日 " + toDate);
        }
        return run(fromDate, toDate);
    }

    @Override
    public StockDailyIndicator findOne(String stockId, String tradeDate) {
        return indicatorDao.findOne(stockId, tradeDate);
    }

    @Override
    public List<StockDailyIndicator> findHistory(String stockId, String endDate, int limit) {
        return indicatorDao.findHistory(stockId, endDate, limit);
    }

    /**
     * 先 SQL（MA 類）再 Python（RSI / KD / MACD）。
     * 兩邊都只 upsert 自己的欄位，其中一邊失敗不影響另一邊，所以分開 try-catch。
     */
    private Map<String, Object> run(String fromDate, String toDate) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", fromDate.equals(toDate) ? fromDate : fromDate + "~" + toDate);

        // 1. SQL：MA / 高低 / 均量 / 報酬率
        boolean maOk;
        try {
            int maRows = indicatorDao.upsertMaIndicators(fromDate, toDate);
            result.put("maRows", maRows);
            maOk = true;
        } catch (Exception e) {
            log.error("❌ [Indicator] MA 指標計算失敗 {}~{}: {}", fromDate, toDate, e.getMessage(), e);
            result.put("maError", e.getMessage());
            maOk = false;
        }

        // 2. Python：RSI / KD / MACD
        Map<String, Object> py = crawlerService.executeIndicatorCalc(fromDate, toDate);
        String pyStatus = String.valueOf(py.get("status"));
        boolean pyOk = "success".equals(pyStatus) || "skip".equals(pyStatus);
        result.put("pythonStatus", pyStatus);
        result.put("pythonMessage", py.get("message"));
        if (py.get("rows") != null) {
            result.put("pythonRows", py.get("rows"));
        }

        // 3. 彙整
        if (maOk && pyOk) {
            result.put("status", "success");
            result.put("message", "技術指標計算完成");
        } else if (maOk || pyOk) {
            result.put("status", "partial");
            result.put("message", maOk ? "MA 指標完成，RSI/KD/MACD 失敗" : "RSI/KD/MACD 完成，MA 指標失敗");
        } else {
            result.put("status", "error");
            result.put("message", "技術指標計算失敗");
        }
        log.info("[Indicator] {} 結果: {}", result.get("date"), result);
        return result;
    }

    private static void validateDate(String date) {
        if (date == null || !DATE_PATTERN.matcher(date).matches()) {
            throw new IllegalArgumentException("日期格式錯誤：" + date + "（請用 yyyyMMdd）");
        }
    }
}
