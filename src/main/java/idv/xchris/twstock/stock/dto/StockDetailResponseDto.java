package idv.xchris.twstock.stock.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockDetailResponseDto {
    String stockId;
    String stockName;
    String category;
    String marketType;
    List<StockHistoryResponseDto> history;

}
