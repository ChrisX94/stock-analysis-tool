package idv.xchris.twstock.stock.job;

import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import idv.xchris.twstock.stock.service.StockCrawlerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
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


    @Scheduled(cron = "0 15 15 * * MON-FRI")
    // 執行排程時，清除今天的市場快照快取
    @Caching(evict = {
            @CacheEvict(value = "marketSnapshot", allEntries = true),
            @CacheEvict(value = "stockDetail", allEntries = true)
    })
    public void autoFetchDailyStock() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        log.info("⏰ [定時任務啟動] 準備派發今日抓取任務並清除舊快取: {}", today);

        try {
            kafkaTemplate.send("stock-fetch-tasks", today, today).get(5, TimeUnit.SECONDS);
            log.info("🚀 [定時任務成功] 日期 {} 已送入 Kafka", today);
        } catch (Exception e) {
            log.error("❌ [定時任務失敗] 無法送入 Kafka: {}", e.getMessage());
        }
    }
    @Scheduled(cron = "0 0 15 * * MON-FRI")
    public void syncStockMaster(){
        Map<String, Object> result = stockCrawlerService.executeSyncMaster();
        log.info(result.get("status").toString());
    }
    @Scheduled(cron = "0 30 15 * * MON-FRI")
    public void syncStockAnalysis(){
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Map<String, Object> result = stockAnalysisService.rightSideStrategy(today);
        String status = result.get("status").toString();
        String targetDate = result.get("date").toString();
        String count = result.get("count").toString();
        String message = result.get("message").toString();
        log.info("syncStockAnalysis Executed Status:[{}], Date:[{}], count:[{}], message:[{}]", status, targetDate, count, message);
    }


}