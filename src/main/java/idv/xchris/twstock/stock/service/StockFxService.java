package idv.xchris.twstock.stock.service;

import idv.xchris.twstock.fx.client.FxClient;
import idv.xchris.twstock.fx.client.FxServiceException;
import idv.xchris.twstock.fx.dto.FxConversion;
import idv.xchris.twstock.stock.dto.StockDetailResponseDto;
import idv.xchris.twstock.stock.dto.StockHistoryResponseDto;
import idv.xchris.twstock.stock.dto.StockPriceFxDto;
import idv.xchris.twstock.stock.repository.StockMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 個股價格的外幣換算 (透過匯率微服務)
 */
@Service
@RequiredArgsConstructor
public class StockFxService {

    private final StockQueryService stockQueryService;
    private final StockMasterRepository masterRepository;
    private final FxClient fxClient;

    /**
     * 最新收盤價換算成外幣，使用「該交易日」的台銀牌告 (沒有就用之前最近一天，並標示 fallback)
     */
    public StockPriceFxDto latestCloseIn(String stockId, String currency, String rateType, String side) {
        if (!masterRepository.existsById(stockId)) {
            throw new FxServiceException(404, "查無股票代號：" + stockId);
        }
        StockDetailResponseDto detail = stockQueryService.getStockFullDetail(stockId, 1);
        if (detail.getHistory() == null || detail.getHistory().isEmpty()
                || detail.getHistory().get(0).getClosePrice() == null) {
            throw new FxServiceException(404, "查無 " + stockId + " 的收盤價");
        }
        StockHistoryResponseDto latest = detail.getHistory().get(0);

        FxConversion fx = fxClient.convert("TWD", currency, latest.getClosePrice(), rateType, side, latest.getTradeDate());

        return StockPriceFxDto.builder()
                .stockId(detail.getStockId())
                .stockName(detail.getStockName())
                .tradeDate(latest.getTradeDate())
                .closePriceTwd(latest.getClosePrice())
                .currency(fx.getTo())
                .closePrice(fx.getResult())
                .rate(fx.getRate())
                .rateType(fx.getRateType())
                .side(fx.getSide())
                .rateDate(fx.getRateDate())
                .fallback(fx.isFallback())
                .notice(fx.getNotice())
                .build();
    }
}
