package idv.xchris.twstock.stock.service.impl;

import idv.xchris.twstock.stock.dao.StockDailyQuoteDao;
import idv.xchris.twstock.common.PageResult;
import idv.xchris.twstock.stock.dto.StockDetailResponseDto;
import idv.xchris.twstock.stock.dto.StockHistoryResponseDto;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.dto.StockSearchRequestDto;
import idv.xchris.twstock.stock.enums.StockSortColumn;
import idv.xchris.twstock.stock.enums.StockSortDir;
import idv.xchris.twstock.stock.model.StockDailyQuote;
import idv.xchris.twstock.stock.model.StockMaster;
import idv.xchris.twstock.stock.repository.StockMasterRepository;
import idv.xchris.twstock.stock.service.StockQueryService;
import idv.xchris.twstock.util.PageUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StockQueryServiceImpl implements StockQueryService {
    @Autowired
    private StockMasterRepository masterRepository;

    @Autowired
    private StockDailyQuoteDao quoteDAO;

    @Autowired
    @Lazy // 避免循環依賴
    private StockQueryServiceImpl self;

    /**
     * 取得股票完整資訊 (基本資料 + 最近行情)
     * 這是給 Swift 個股詳情頁面最方便的 API 資料來源
     */
    @Override
    @Cacheable(value = "stockDetail", key = "#stockId + '_' + #limit")
    public StockDetailResponseDto getStockFullDetail(String stockId, Integer limit) {
        // 透過 JDBC DAO 取得最近行情資料 (StockDailyQuote)
        return toDetail(stockId, quoteDAO.getHistoryQuotes(stockId, limit));
    }

    /**
     * 截至 endDate 的基本資料 + 行情（AI 分析過去某日時使用）
     */
    @Override
    @Cacheable(value = "stockDetail", key = "#stockId + '_' + #endDate + '_' + #limit")
    public StockDetailResponseDto getStockFullDetail(String stockId, String endDate, Integer limit) {
        return toDetail(stockId, quoteDAO.getHistoryQuotes(stockId, endDate, limit));
    }

    private StockDetailResponseDto toDetail(String stockId, List<StockDailyQuote> history) {
        // 透過 JPA 取得基本資料 (StockMaster)；查不到時給明確訊息（原本 orElse(null) 會造成 NPE）
        StockMaster info = masterRepository.findById(stockId)
                .orElseThrow(() -> new IllegalArgumentException("查無股票代號：" + stockId));
        StockDetailResponseDto dto = new StockDetailResponseDto();
        dto.setStockId(info.getStockId());
        dto.setStockName(info.getStockName());
        dto.setCategory(info.getCategory());
        dto.setMarketType(info.getMarketType());
        List<StockHistoryResponseDto> historyDto = history.stream()
                .map(h -> StockHistoryResponseDto.builder()
                        .tradeDate(h.getTradeDate())
                        .tradeVolume(h.getTradeVolume())
                        .transactionCount(h.getTransactionCount())
                        .tradeValue(h.getTradeValue())
                        .openPrice(h.getOpenPrice())
                        .highPrice(h.getHighPrice())
                        .lowPrice(h.getLowPrice())
                        .closePrice(h.getClosePrice())
                        .priceChange(h.getPriceChange())
                        .peRatio(h.getPeRatio())
                        .build())
                .collect(Collectors.toList());
        dto.setHistory(historyDto);

        return dto;
    }

    /**
     * 搜尋股票清單
     */
    public PageResult<StockMaster> allTWSEStockList(Integer page, Integer size) {
        List<StockMaster> masters = self.getAllStockDetail();
        List<StockMaster> filteredMasters = masters.stream()
                .filter(s -> "twse".equalsIgnoreCase(s.getMarketType()))
                .collect(Collectors.toList());
        long total = filteredMasters.size();
        List<StockMaster> pageList = PageUtils.getPagedList(filteredMasters, page, size);
        return PageResult.of(pageList, page, size, total);
    }

    /**
     * 取得特定日期的全市場行情 (例如做漲跌幅排行)
     */
    @Override // get from DB directly
    public PageResult<StockQuoteWithInfoDto> getMarketQuoteByDate(String date, String sort, String dir, Integer page, Integer size) {
        List<StockQuoteWithInfoDto> content = quoteDAO.getMarketQuotesByDate(date, sort, dir);
        long total = quoteDAO.countQuotesByDate(date);
        List<StockQuoteWithInfoDto> pageList = PageUtils.getPagedList(content, page, size);
        return PageResult.of(pageList, page, size, total);
    }


    @Override // get from redis(if redis has data)
    public PageResult<StockQuoteWithInfoDto> getMarketQuoteByDateWithCache(String date, String sort, String dir, Integer page, Integer size) {
        // 1. Get all daily quote
        List<StockQuoteWithInfoDto> data = self.getAllQuoteByDate(date);
        // 2. Get number of data
        long total = quoteDAO.countQuotesByDate(date);
        StockSortColumn sortCol = StockSortColumn.of(sort);
        String dirValue = StockSortDir.fromAlias(dir);
        // 3. 建立排序器 (Comparator)
        // 利用 Enum 裡的 extractor (Lambda) 直接指定要比哪個欄位
        Comparator<StockQuoteWithInfoDto> comparator = Comparator.comparing(sortCol.getExtractor());
        // 4. 判斷是否需要反轉 (降序)
        if ("DESC".equalsIgnoreCase(dirValue)) {
            comparator = comparator.reversed();
        }
        // 5. 執行排序與分頁
        List<StockQuoteWithInfoDto> sortedData = data.stream()
                .sorted(comparator)
                .collect(Collectors.toList());

        List<StockQuoteWithInfoDto> pageList = PageUtils.getPagedList(sortedData, page, size);
        return PageResult.of(pageList, page, size, total);
    }


    public PageResult<StockQuoteWithInfoDto> advanceSearchQuery(StockSearchRequestDto reqParam) {
        List<StockQuoteWithInfoDto> allMatchedList = quoteDAO.advanceSearchMarketQuotes(
                reqParam.getTradeDate(),
                reqParam.getKeyword(),
                reqParam.getCategory(),
                reqParam.getMinTradeVolume(),
                reqParam.getMaxTradeVolume(),
                reqParam.getMinTransactionCount(),
                reqParam.getMaxTransactionCount(),
                reqParam.getMinTradeValue(),
                reqParam.getMaxTradeValue(),
                reqParam.getMinClosePrice(),
                reqParam.getMaxClosePrice(),
                reqParam.getMinPeRatio(),
                reqParam.getMaxPeRatio(),
                reqParam.getSort(),
                reqParam.getDir()
        );

        if (allMatchedList == null) {
            allMatchedList = Collections.emptyList();
        }

        int page = (reqParam.getPage() == null) ? 0 : reqParam.getPage();
        int size = (reqParam.getSize() == null) ? 20 : reqParam.getSize();

        long totalCount = allMatchedList.size();
        List<StockQuoteWithInfoDto> pageList = PageUtils.getPagedList(allMatchedList, page, size);
        return PageResult.of(pageList, page, size, totalCount);
    }


    @Override
    @Cacheable(
            value = "marketSnapshot",
            key = "#date"
    )
    public List<StockQuoteWithInfoDto> getAllQuoteByDate (String date){
        List<StockQuoteWithInfoDto> allQuote = quoteDAO.getMarketQuotesByDate(date);
        log.info(">>> getAllQuoteByDate [Cache Miss] get data from DB for {}", date);
        return allQuote;
    }

    @Override
    @Cacheable(
            value = "stock_master"
    )
    public List<StockMaster> getAllStockDetail() {
        log.info(">>> getAllStockDetail [Cache Miss] get data from DB");
        List<StockMaster> masters = masterRepository.findAll();
        return masters;
    }

    @Override
    @Cacheable(
            value = "latest_date"
    )
    public String getLatestTradeDate() {
        log.info(">>> getLatestTradeDate [Cache Miss] get data from DB");
        return quoteDAO.getLatestTradeDate();
    }

    @Override
    @CacheEvict(value = "latest_date", allEntries = true)
    public void refreshLatestTradeDateCache(){
        log.info(">>> refreshLatestTradeDateCache Executed");
    }

}
