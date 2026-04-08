package idv.xchris.twstock.stock.service.impl;

import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dao.AdsDailyStockAnalysisDao;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyRequestDto;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;
import idv.xchris.twstock.stock.enums.StockSignal;
import idv.xchris.twstock.stock.enums.StockTick;
import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;
import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import idv.xchris.twstock.util.PageUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AdsDailyStockAnalysisServiceImpl implements AdsDailyStockAnalysisService {
    @Autowired
    private AdsDailyStockAnalysisDao analysisDao;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    // 定義 Key 的前綴規範
    private static final String CACHE_KEY_PREFIX_RSS = "stock:analysis:RSS:";

    public Map<String, Object> rightSideStrategy(String targetDate){
        Map<String, Object> result = new HashMap<>();
        // 檢查原始表當天是否有資料
        if (!analysisDao.hasDataOnDate(targetDate)) {
            result.put("status", "skip");
            result.put("date", targetDate);
            result.put("message", targetDate + " 為休市日或尚未爬取資料，跳過分析。");
            result.put("count", 0);
            return result;
        }

        try {
            // 1. 執行 ETL 運算與實體表寫入
            // 此方法內含：DELETE 舊資料 -> INSERT 運算後的新資料
            int affectedRows = analysisDao.executeDailyEtl(targetDate);

            // --- [主動預熱開始] ---
            // ETL 完成後，立刻從 DB 撈出最新的資料並同步到 Redis
            List<AdsDailyStockAnalysis> freshData = analysisDao.getAnalysisByDate(targetDate);
            List<StockRightSideStrategyResponseDto> dtoList = freshData.stream()
                    .map(this::convertToDto)
                    .collect(Collectors.toList());

            String redisKey = CACHE_KEY_PREFIX_RSS + targetDate;
            // 存入 Redis，並設定 24 小時過期 (避免佔用永久記憶體)
            redisTemplate.opsForValue().set(redisKey, dtoList, 1, TimeUnit.HOURS);
            // --- [主動預熱結束] ---


            // 2. 封裝成功資訊
            result.put("status", "success");
            result.put("date", targetDate);
            result.put("count", affectedRows);
            result.put("message", "右側交易策略分析完成");

            // TODO: 這裡可以接著呼叫 TelegramService 發送通知
            // telegramService.sendNotify(targetDate, affectedRows);

        } catch (Exception e) {
            // 3. 異常處理
            result.put("status", "error");
            result.put("date", targetDate);
            result.put("message", "分析失敗: " + e.getMessage());
            result.put("count", 0);
            e.printStackTrace();
        }
        return result;
    }

    /**
     * 取得特定日期的右側交易策略選股結果
     * 被動讀取 (Lazy Loading / Cache-Aside)
     * 讀取時先看 Redis，沒有才看 DB
     */
    @Override
    public PageResult<StockRightSideStrategyResponseDto> getRightSideStrategyList(String targetDate, Integer page, Integer size) {
        String redisKey = CACHE_KEY_PREFIX_RSS + targetDate;
        // 1. 嘗試從 Redis 獲取整天份的 DTO 列表
        List<StockRightSideStrategyResponseDto> allData = (List<StockRightSideStrategyResponseDto>) redisTemplate.opsForValue().get(redisKey);
        // 2. 如果 Redis 沒資料 (Cache Miss)，則從 DB 撈取並回寫 Redis
        if (allData == null) {
            log.info("Cache Miss get data from DB");
            List<AdsDailyStockAnalysis> analysisList = analysisDao.getAnalysisByDate(targetDate);
            allData = analysisList.stream()
                    .map(this::convertToDto)
                    .collect(Collectors.toList());
            // 回寫 Redis (Lazy Loading)
            if (!allData.isEmpty()) {
                redisTemplate.opsForValue().set(redisKey, allData, 1, TimeUnit.HOURS);
            }
        } else {
            log.info("Cache Hit! get data from Redis");
        }
        // 3. 執行分頁邏輯
        List<StockRightSideStrategyResponseDto> pageList = PageUtils.getPagedList(allData, page, size);
        return PageResult.of(pageList, page, size, (long) allData.size());
    }

    public PageResult<StockRightSideStrategyResponseDto> findRightSideStrategyList(StockRightSideStrategyRequestDto reqParam) {
        String tradeDate = reqParam.getTradeDate();
        String stockIdOrStockName = reqParam.getStockIdOrStockName();
        String industry = reqParam.getIndustry();
        StockSignal signal = reqParam.getSignal();
        StockTick tickSize = reqParam.getTickSize();
        Integer page = reqParam.getPage();
        Integer size = reqParam.getSize();
        List<AdsDailyStockAnalysis> analysisList = analysisDao.findStockAnalysis(tradeDate, stockIdOrStockName, industry, signal, tickSize);
        List<StockRightSideStrategyResponseDto> data = analysisList.stream()
                .map(vo -> convertToDto(vo)).collect(Collectors.toList());
        List<StockRightSideStrategyResponseDto> pageList = PageUtils.getPagedList(data, page, size);

        return PageResult.of(pageList, page, size, (long) data.size());
    }

    /*
    * VO 轉 DTO 的私有方法
     */
    private StockRightSideStrategyResponseDto convertToDto(AdsDailyStockAnalysis vo) {
        return StockRightSideStrategyResponseDto.builder()
                .tradeDate(vo.getTradeDate())
                .stockId(vo.getStockId())
                .stockName(vo.getStockName())
                .industry(vo.getIndustry())
                .openPrice(vo.getOpenPrice())
                .closePrice(vo.getClosePrice())
                .highPrice(vo.getHighPrice())
                .lowPrice(vo.getLowPrice())
                .volumeQty(vo.getVolumeQty())
                .priceChange(vo.getPriceChange())
                .changePercent(vo.getChangePercent())
                .amplitude(vo.getAmplitude())
                .volChange(vo.getVolChange())
                .volChangePercent(vo.getVolChangePercent())
                .signalType(vo.getSignalType())
                .tickSize(vo.getTickSize())
                .build();
    }


}
