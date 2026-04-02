package idv.xchris.twstock.util;

import idv.xchris.twstock.stock.dto.StockRightSideStrategyResponseDto;

import java.util.List;

public class TelegramMessageUtils {

    /**
     * 將 DTO 列表轉為表格字串
     */
    public static String buildStockDetailedCard(List<StockRightSideStrategyResponseDto> dataList) {
        StringBuilder sb = new StringBuilder();
        sb.append("🚀 <b>右側策略掃描結果</b>\n\n");

        for (StockRightSideStrategyResponseDto dto : dataList) {
            sb.append("<b>[").append(dto.getStockId()).append(" ").append(dto.getStockName()).append("]</b>\n");
            sb.append("💰 收盤：<code>").append(dto.getClosePrice()).append("</code> (").append(dto.getChangePercent()).append("%)\n");
            sb.append("🏭 產業：").append(dto.getIndustry()).append("\n");
            sb.append("📈 訊號：<code>").append(dto.getSignalType()).append("</code>\n");
            sb.append("📊 量增：").append(dto.getVolChangePercent()).append("%\n");
            sb.append("----------------------------\n");
        }

        if (dataList.isEmpty()) {
            sb.append("<i>今日無符合條件之標的</i>");
        }

        return sb.toString();
    }

    /**
     * 簡單的文字警告
     */
    public String buildAlert(String serviceName, String error) {
        return "⚠️ <b>服務異常告警</b>\n" +
                "項目：" + serviceName + "\n" +
                "原因：<code>" + error + "</code>";
    }
}
