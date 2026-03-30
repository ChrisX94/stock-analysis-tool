package idv.xchris.twstock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableCaching  // for redis
@SpringBootApplication
@EnableScheduling  // 啟動定時任務功能
public class TwStockApplication {

    public static void main(String[] args) {
        SpringApplication.run(TwStockApplication.class, args);
    }

}
