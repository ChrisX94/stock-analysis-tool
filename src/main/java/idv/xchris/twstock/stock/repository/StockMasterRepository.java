package idv.xchris.twstock.stock.repository;

import idv.xchris.twstock.stock.model.StockMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockMasterRepository extends JpaRepository<StockMaster, String> {
    // 透過 JPA 自動生成的查詢
    List<StockMaster> findByCategory(String category);
    List<StockMaster> findByStockNameContaining(String keyword);
}