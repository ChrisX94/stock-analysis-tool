package idv.xchris.twstock.stock.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_master")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockMaster {

    @Id
    @Column(name = "stock_id", length = 50)
    private String stockId;

    @Column(name = "stock_name", nullable = false, length = 100)
    private String stockName;

    @Column(length = 50)
    private String category;

    @Column(name = "market_type", length = 20)
    private String marketType;

    private LocalDate date; // 對應 FinMind 取得的 master 資料日期

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}