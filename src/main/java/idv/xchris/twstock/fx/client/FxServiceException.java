package idv.xchris.twstock.fx.client;

import lombok.Getter;

/**
 * 呼叫匯率服務失敗。status：匯率服務回的狀態碼 (400 參數錯誤 / 404 查無幣別 / 422 無此牌告)，
 * 連不上或逾時為 503
 */
@Getter
public class FxServiceException extends RuntimeException {
    private final int status;

    public FxServiceException(int status, String message) {
        super(message);
        this.status = status;
    }

    public FxServiceException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }
}
