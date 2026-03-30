package idv.xchris.twstock.common;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 捕捉所有未知的 RuntimeException
     */
    @ExceptionHandler(RuntimeException.class)
    public ApiResponse<Object> handleRuntimeException(RuntimeException e) {
        // 打印錯誤日誌到控制台，方便後端工程師排錯
        e.printStackTrace();

        // 統一回傳給前端的格式
        return ApiResponse.<Object>builder()
                .status(500)
                .message("伺服器發生意外錯誤：" + e.getMessage())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 你也可以針對特定的異常做處理，例如：找不到資料
     */
    @ExceptionHandler(NullPointerException.class)
    public ApiResponse<Object> handleNullPointer(NullPointerException e) {
        return ApiResponse.<Object>builder()
                .status(400)
                .message("傳入的參數或資料為空，請檢查請求內容")
                .timestamp(System.currentTimeMillis())
                .build();
    }
}