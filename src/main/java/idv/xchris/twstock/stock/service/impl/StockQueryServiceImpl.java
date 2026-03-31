package idv.xchris.twstock.stock.service.impl;

import idv.xchris.twstock.stock.dao.StockDailyQuoteDao;
import idv.xchris.twstock.stock.dto.PageResult;
import idv.xchris.twstock.stock.dto.StockQuoteWithInfoDto;
import idv.xchris.twstock.stock.model.StockDailyQuote;
import idv.xchris.twstock.stock.model.StockMaster;
import idv.xchris.twstock.stock.repository.StockMasterRepository;
import idv.xchris.twstock.stock.service.StockQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class StockQueryServiceImpl implements StockQueryService {
    @Autowired
    private StockMasterRepository masterRepository;

    @Autowired
    private StockDailyQuoteDao quoteDAO;

    /**
     * 取得股票完整資訊 (基本資料 + 最近行情)
     * 這是給 Swift 個股詳情頁面最方便的 API 資料來源
     */
    @Override
    @Cacheable(value = "stockDetail", key = "#stockId + '_' + #limit")
    public Map<String, Object> getStockFullDetail(String stockId, Integer limit) {
        Map<String, Object> result = new HashMap<>();

        // 1. 透過 JPA 取得基本資料 (StockMaster)
        StockMaster info = masterRepository.findById(stockId).orElse(null);

        // 2. 透過 JDBC DAO 取得行情資料 (StockDailyQuote)
        List<StockDailyQuote> history = quoteDAO.getHistoryQuotes(stockId, limit);

        result.put("info", info);
        result.put("history", history);

        return result;
    }

    /**
     * 搜尋股票清單
     */
    public List<StockMaster> searchStocks(String keyword) {
        return masterRepository.findByStockNameContaining(keyword);
    }

    /**
     * 取得特定日期的全市場行情 (例如做漲跌幅排行)
     */
    @Override
    @Cacheable(
            value = "marketSnapshot",
            key = "#date + '-' + #sort + '-' + #dir + '-' + #page + '-' + #size"
    )
    public PageResult<StockQuoteWithInfoDto> getMarketQuoteByDate(String date, String sort, String dir, Integer page, Integer size) {
        System.out.println("🚀 [Cache Miss] 從資料庫抓取市場快照: " + date);
        // 1. 計算位移量 (Offset)
        Integer offset = (page - 1) * size;

        // 2. 向 DAO 拿「這一頁」的資料清單
        // 注意：這裡傳入的是 limit 和 offset
        List<StockQuoteWithInfoDto> content = quoteDAO.getMarketQuotesByDate(date, sort, dir, size, offset);

        // 3. 向 DAO 拿「總筆數」
        long total = quoteDAO.countQuotesByDate(date);

        // 4. 把兩樣東西裝進 PageResult
        PageResult<StockQuoteWithInfoDto> pageResult = new PageResult<>();
        pageResult.setContent(content);
        pageResult.setTotal(total);
        pageResult.setPage(page);
        pageResult.setSize(size);
        // 下面等同return
//        int totalPages = (int) Math.ceil((double) total / size);
//        pageResult.setTotalPages(totalPages);
//        return pageResult;
         return PageResult.of(content, page, size, total);
    }

}
