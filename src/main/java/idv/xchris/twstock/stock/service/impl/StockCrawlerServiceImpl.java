package idv.xchris.twstock.stock.service.impl;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import idv.xchris.twstock.stock.service.StockCrawlerService;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j; // 匯入 Lombok 的註解

@Slf4j
@Service
public class StockCrawlerServiceImpl implements StockCrawlerService {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    private static final String TOPIC = "stock-fetch-tasks";

    @Value("${stock.python.exe}")
    private String pythonExe;

    @Value("${stock.daily.price.script.path}")
    private String dailyPriceScriptPath;

    @Value("${stock.master.script.path}")
    private String stockMasterScriptPath;

    @Value("${stock.master.retry_scheduler.path}")
    private String retrySchedulerPath;

    @Value("${stock.indicator.script.path}")
    private String indicatorScriptPath;

    @Value("${findmind.token}")
    private String findmindToken;

    @Value("${stock.db.user}")
    private String dbUser;

    @Value("${stock.db.password}")
    private String dbPw;

    @Value("${stock.db.host}")
    private String dbHost;

    @Value("${stock.db.port}")
    private String dbPort;

    @Value("${stock.db.name}")
    private String dbName;

    @Value("${spring.kafka.bootstrap-servers}")
    private String kafkaBootstrapServers;

    private final Gson gson = new Gson(); // 初始化 Gson

    // 注入 CacheManager 手動清除，或是用註解
    @Autowired
    private CacheManager cacheManager;

    @Override
    @Caching(evict = {
            @CacheEvict(value = "marketSnapshot", allEntries = true),
            @CacheEvict(value = "stockDetail", allEntries = true)
    })
    public Map<String, Object> executeCrawl(String dateStr) {
        try {
            // 1. 發送訊息並取得 Future 物件
            CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(TOPIC, dateStr, dateStr);

            // 2. 註冊回呼函式 (Callback)，用來印出「共乘」資訊 (MetaData)
            future.whenComplete((result, ex) -> {
                if (ex == null) {
                    RecordMetadata metadata = result.getRecordMetadata();
                    log.info("✅ Kafka 傳送成功 | Topic: {} | Partition: {} | Offset: {} | Date: {}",
                            metadata.topic(),
                            metadata.partition(),
                            metadata.offset(),
                            dateStr);
                } else {
                    log.error("❌ Kafka 傳送失敗 | Date: {} | Error: {}", dateStr, ex.getMessage());
                }
            });

            // 3. 設定逾時等待 (防止 Kafka 斷線導致 API 卡死)
            future.get(5, TimeUnit.SECONDS);

            return Map.of(
                    "status", "success",
                    "date", dateStr,
                    "message", "任務已送出，Redis 舊快取已失效"
            );
        } catch (Exception e) {
            log.error("❌ Kafka 連線異常: {}", e.getMessage());
            return Map.of("status", "error", "message", "Kafka 發送超時或異常");
        }
    }


//  Execute directly from Python
    @Override
    public Map<String, Object> executeCrawlDirectlyFromPy(String dateStr) {
        Map<String, Object> finalResult = new HashMap<>();
        try {
            List<String> command = new ArrayList<>();
            command.add(pythonExe);
            command.add(dailyPriceScriptPath);
            command.add(dateStr);

            if (command.contains(null)) {
                throw new RuntimeException("發現參數中有 NULL 值，請檢查 application.properties！");
            }

            ProcessBuilder pb = createPythonProcess(command);

            Process process = pb.start();

            String lastLine = "";
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.trim().isEmpty()) {
                        lastLine = line;
                    }
                    log.info("Message From Python: {}", line);
                }
            }

            int exitCode = process.waitFor();
            log.info("Python executed，Exit Code: {}", exitCode);
            
            // 定義 Gson 轉換的型別 (Map<String, Object>)
            Type mapType = new TypeToken<Map<String, Object>>(){}.getType();

            if (exitCode == 0 && !lastLine.isEmpty()) {
                // 使用 Gson 將最後一行的 JSON 字串轉為 Map
                return gson.fromJson(lastLine, mapType);
            } else {
                finalResult.put("status", "error");
                finalResult.put("message", "Python 執行失敗或未回傳 JSON。退出碼: " + exitCode);
                return finalResult;
            }

        } catch (Exception e) {
            e.printStackTrace();
            finalResult.put("status", "error");
            finalResult.put("message", "Java 異常: " + e.getMessage());
            return finalResult;
        }
    }

    @Override
    public Map<String, Object> executeSyncMaster() {
        Map<String, Object> finalResult = new HashMap<>();
        List<String> command = new ArrayList<>();
        command.add(pythonExe);
        command.add(stockMasterScriptPath);

        log.info("🚀 準備執行同步主檔腳本: {}", String.join(" ", command));

        try {
            ProcessBuilder pb = createPythonProcess(command);
            Process process = pb.start();

            String lastLine = "";
            // 讀取輸出，但我們只關心最後一行
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[Python Raw Log]: {}", line);
                    if (!line.trim().isEmpty()) {
                        lastLine = line; // 持續更新，最後會留在 JSON 那一行
                    }
                }
            }

            int exitCode = process.waitFor();
            log.info("🏁 Python 執行結束，Exit Code: {}", exitCode);

            String jsonOutput = lastLine.trim();

            // 判斷最後一行是否為有效的 JSON 物件
            if (jsonOutput.startsWith("{") && jsonOutput.endsWith("}")) {
                Type mapType = new TypeToken<Map<String, Object>>(){}.getType();
                return gson.fromJson(jsonOutput, mapType);
            } else {
                finalResult.put("status", "error");
                finalResult.put("message", "格式錯誤: " + jsonOutput);
                return finalResult;
            }

        } catch (Exception e) {
            log.error("❌ Java 呼叫 Python 發生異常: {}", e.getMessage());
            finalResult.put("status", "error");
            finalResult.put("message", "Java 異常: " + e.getMessage());
            return finalResult;
        }
    }

    /**
     * 執行失敗任務重試腳本 (Retry Scheduler)
     * 從資料庫撈取 status='failed' 的任務並重新射入 Kafka
     */
    @Override
    public Map<String, Object> executeRetryFailedTasks() {
        Map<String, Object> finalResult = new HashMap<>();
        List<String> command = new ArrayList<>();

        command.add(pythonExe);
        command.add(retrySchedulerPath);

        log.info("🔄 啟動錯誤任務重發機制: {}", String.join(" ", command));

        try {
            ProcessBuilder pb = createPythonProcess(command);
            Process process = pb.start();

            StringBuilder outputBuffer = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[Retry Script Log]: {}", line);
                    outputBuffer.append(line).append("\n");
                }
            }

            int exitCode = process.waitFor();
            log.info("🏁 重試腳本執行結束，Exit Code: {}", exitCode);

            if (exitCode == 0) {
                finalResult.put("status", "success");
                finalResult.put("message", "重試任務已重新發送至 Kafka 隊列");
                finalResult.put("details", outputBuffer.toString());
            } else {
                finalResult.put("status", "error");
                finalResult.put("message", "腳本執行失敗，退出碼: " + exitCode);
            }
            return finalResult;

        } catch (Exception e) {
            log.error("❌ 執行重試腳本發生異常: {}", e.getMessage());
            finalResult.put("status", "error");
            finalResult.put("message", "Java 異常: " + e.getMessage());
            return finalResult;
        }
    }

    /**
     * 建立 Python 子程序，DB / Kafka / FinMind 設定透過環境變數傳入
     * (由 crawler_service/config.py 讀取)，避免密碼出現在命令列參數與 log 中
     */
    /**
     * 執行 crawler_service/calc_indicators.py：計算 RSI / KD / MACD 並寫入 stock_daily_indicators
     * 腳本最後一行輸出 JSON：{"status": "success|skip|error", "message": ..., "rows": ..., "affected": ...}
     *
     * @param fromDate yyyyMMdd
     * @param toDate   yyyyMMdd（單日時與 fromDate 相同）
     */
    @Override
    public Map<String, Object> executeIndicatorCalc(String fromDate, String toDate) {
        Map<String, Object> finalResult = new HashMap<>();
        List<String> command = new ArrayList<>();
        command.add(pythonExe);
        command.add(indicatorScriptPath);
        command.add(fromDate);
        command.add(toDate);

        log.info("🚀 準備執行指標計算腳本: {}", String.join(" ", command));

        try {
            ProcessBuilder pb = createPythonProcess(command);
            Process process = pb.start();

            String lastLine = "";
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.info("[Indicator Script Log]: {}", line);
                    if (!line.trim().isEmpty()) {
                        lastLine = line;
                    }
                }
            }

            // 回補整年約 10 秒；設 10 分鐘上限避免卡住排程執行緒
            if (!process.waitFor(10, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                finalResult.put("status", "error");
                finalResult.put("message", "指標計算逾時（超過 10 分鐘）");
                return finalResult;
            }
            log.info("🏁 指標計算腳本結束，Exit Code: {}", process.exitValue());

            // 腳本在失敗時也會輸出 JSON（exit code 1），所以不論 exit code 都先嘗試解析
            String jsonOutput = lastLine.trim();
            if (jsonOutput.startsWith("{") && jsonOutput.endsWith("}")) {
                Type mapType = new TypeToken<Map<String, Object>>(){}.getType();
                return gson.fromJson(jsonOutput, mapType);
            }
            finalResult.put("status", "error");
            finalResult.put("message", "格式錯誤: " + jsonOutput);
            return finalResult;

        } catch (Exception e) {
            log.error("❌ Java 呼叫指標計算腳本發生異常: {}", e.getMessage());
            finalResult.put("status", "error");
            finalResult.put("message", "Java 異常: " + e.getMessage());
            return finalResult;
        }
    }

    private ProcessBuilder createPythonProcess(List<String> command) {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Map<String, String> env = pb.environment();
        env.put("DB_HOST", dbHost);
        env.put("DB_PORT", dbPort);
        env.put("DB_USER", dbUser);
        env.put("DB_PASSWORD", dbPw);
        env.put("DB_NAME", dbName);
        env.put("KAFKA_BOOTSTRAP_SERVERS", kafkaBootstrapServers);
        env.put("FINMIND_TOKEN", findmindToken);
        return pb;
    }
}
