package idv.xchris.twstock.stock.service.impl;

import idv.xchris.twstock.stock.dao.AdsDailyStockAnalysisDao;
import idv.xchris.twstock.stock.dto.StockRightSideStrategyDto;
import idv.xchris.twstock.stock.model.AdsDailyStockAnalysis;
import idv.xchris.twstock.stock.service.AdsDailyStockAnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdsDailyStockAnalysisServiceImpl implements AdsDailyStockAnalysisService {
    @Autowired
    private AdsDailyStockAnalysisDao analysisDao;

    public Map<String, Object> rightSideStrategy(String targetDate){
        Map<String, Object> result = new HashMap<>();
        // 檢查原始表當天是否有資料
        if (!analysisDao.hasDataOnDate(targetDate)) {
            result.put("status", "skip");
            result.put("message", targetDate + " 為休市日或尚未爬取資料，跳過分析。");
            return result;
        }

        try {
            // 1. 執行 ETL 運算與實體表寫入
            // 此方法內含：DELETE 舊資料 -> INSERT 運算後的新資料
            int affectedRows = analysisDao.executeDailyEtl(targetDate);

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
            result.put("message", "分析失敗: " + e.getMessage());
            e.printStackTrace();
        }
        return result;
    }

    /**
     * 取得特定日期的右側交易策略選股結果
     */
    @Override
    public List<StockRightSideStrategyDto> getRightSideStrategyList(String targetDate) {
        // 1. 從 DAO 取得 VO 列表
        List<AdsDailyStockAnalysis> analysisList = analysisDao.getAnalysisByDate(targetDate);
        // 2. 將 VO 轉換為 DTO 輸出
        List<StockRightSideStrategyDto> list = new ArrayList<>();
        for (AdsDailyStockAnalysis vo : analysisList) {
            StockRightSideStrategyDto dto = convertToDto(vo);
            list.add(dto);
        }
        return list;
    }

    /*
    * VO 轉 DTO 的私有方法
     */
    private StockRightSideStrategyDto convertToDto(AdsDailyStockAnalysis vo) {
        return StockRightSideStrategyDto.builder()
                .tradDate(vo.getTradeDate())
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
