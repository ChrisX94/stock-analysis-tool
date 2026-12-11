package idv.xchris.twstock.stock.job;

import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import idv.xchris.twstock.stock.service.StockCrawlerService;
import idv.xchris.twstock.stock.service.StockIndicatorService;
import idv.xchris.twstock.stock.service.StockQueryService;
import idv.xchris.twstock.user.model.User;
import idv.xchris.twstock.user.service.UserService;
import idv.xchris.twstock.util.TelegramNotifyApp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class StockJob {
    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private StockCrawlerService stockCrawlerService;
    @Autowired
    private AdsDailyStockAnalysisService stockAnalysisService;
    @Autowired
    private StockQueryService stockQueryService;
    @Autowired
    private StockIndicatorService stockIndicatorService;
    @Autowired
    private TelegramNotifyApp telegramNotifyApp;
    @Autowired
    private UserService userService;


    @Scheduled(cron = "0 5 16 * * MON-FRI")
    // 執行排程時，清除今天的市場快照快取
    @Caching(evict = {
            @CacheEvict(value = "marketSnapshot", allEntries = true),
            @CacheEvict(value = "stockDetail", allEntries = true)
    })
    public void autoFetchDailyStock() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        log.info("⏰ [定時任務啟動] 準備派發今日抓取任務並清除舊快取: {}", today);
        String TelMsg;
        try {
            kafkaTemplate.send("stock-fetch-tasks", today, today).get(5, TimeUnit.SECONDS);
            log.info("🚀 [定時任務成功] 日期 {} 已送入 Kafka", today);
            TelMsg = " [定時任務成功] 日期" + today+ "已送入 Kafka" ;
        } catch (Exception e) {
            log.error("❌ [定時任務失敗] 無法送入 Kafka: {}", e.getMessage());
            TelMsg = "[定時任務失敗] 無法送入 Kafka: " + today+ "||" +  e.getMessage() ;
        }
        stockQueryService.refreshLatestTradeDateCache();
        sendTelMsg(TelMsg);

    }
    @Scheduled(cron = "0 0 16 * * MON-FRI")
    public void syncStockMaster(){
        Map<String, Object> result = stockCrawlerService.executeSyncMaster();
        log.info(result.get("status").toString());
        sendTelMsg(result.get("status").toString());

    }
    @Scheduled(cron = "0 15 16 * * MON-FRI")
    public void syncStockAnalysis(){
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Map<String, Object> result = stockAnalysisService.rightSideStrategy(today);
        String status = result.get("status").toString();
        String targetDate = result.get("date").toString();
        String count = result.get("count").toString();
        String message = result.get("message").toString();
        log.info("syncStockAnalysis Executed Status:[{}], Date:[{}], count:[{}], message:[{}]", status, targetDate, count, message);
        String msg = String.format(
                "步執行報告\n" +
                        "狀態：[%s]," +
                        "日期：[%s]\n" +
                        "數量：[%s]\n" +
                        "訊息：[%s]",
                status, targetDate, count, message);
        sendTelMsg(msg);
    }

    /**
     * 全市場技術指標（MA / RSI / KD / MACD → stock_daily_indicators）
     * 排在右側策略分析 (16:15) 之後；休市日 / 尚未爬取會自動 skip
     */
    @Scheduled(cron = "0 20 16 * * MON-FRI")
    public void syncStockIndicators() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Map<String, Object> result = stockIndicatorService.calculateDaily(today);
        String status = String.valueOf(result.get("status"));
        String message = String.valueOf(result.get("message"));
        log.info("syncStockIndicators Executed Status:[{}], Date:[{}], message:[{}]", status, today, message);
        // 只在非成功時通知，避免每天多一則訊息
        if (!"success".equals(status) && !"skip".equals(status)) {
            sendTelMsg(String.format("技術指標計算報告\n狀態：[%s]\n日期：[%s]\n訊息：[%s]", status, today, message));
        }
    }

    @Scheduled(cron = "0 30 16 * * MON-FRI")
    public void executeRetryFailedTasks() {
        log.info("⏰ [Scheduled Task] 啟動定時錯誤補彈程序...");
        Map<String, Object> result = stockCrawlerService.executeRetryFailedTasks();

        String status = result.get("status").toString();
        String message = result.get("message").toString();

        if ("success".equals(status)) {
            log.info("✅ 重試任務執行成功: {}", message);
            // 如果有 details 也可以印出來
            if (result.containsKey("details")) {
                log.debug("📄 執行細節: \n{}", result.get("details"));
            }
        } else {
            log.error("❌ 重試任務執行失敗: {}", message);
        }
    }

    @Scheduled(cron = "0 0/5 * * * MON-FRI")
    public void refreshLatestTradeDateCache() {
        log.info("Job refreshLatestTradeDateCache Executed");
        stockQueryService.refreshLatestTradeDateCache();
    }


    private void sendTelMsg(String msg) {
        List<User> users = userService.findAll();
        for (User user : users) {
            if(user != null) {
                telegramNotifyApp.sendMessage(user.getTelegramId(), msg);
            }
        }
    }


}