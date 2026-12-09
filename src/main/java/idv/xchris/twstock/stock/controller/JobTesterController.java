package idv.xchris.twstock.stock.controller;

import idv.xchris.twstock.stock.job.StockJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@CrossOrigin(origins = "http://localhost:4200") // 👈 允許 Angular 前端 (爬蟲與排程管理頁) 存取
@Slf4j
@RestController
@RequestMapping("/api/job")
public class JobTesterController {
    @Autowired
    StockJob stockJob;

    @GetMapping("/syncStockAnalysis")
    public void syncStockAnalysis(){
        stockJob.syncStockAnalysis();
        log.info("manually syncStockAnalysis Executed");
    }

    @GetMapping("/autoFetchDailyStock")
    public void autoFetchDailyStock(){
        stockJob.autoFetchDailyStock();
        log.info("manually autoFetchDailyStock Executed");
    }
    @GetMapping("/refreshLatestTradeDateCache")
    public void refreshLatestTradeDateCache(){
        stockJob.refreshLatestTradeDateCache();
        log.info("manually refreshLatestTradeDateCache Executed");
    }


}
