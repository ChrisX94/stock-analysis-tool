package idv.xchris.twstock.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 💡 關鍵修正：專門捕捉 @Valid 驗證失敗的異常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Object> handleValidationException(MethodArgumentNotValidException e) {
        // 從異常中取出你在 DTO 定義的 message (例如: "成交量不能為負數")
        String errorMessage = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(", "));

        log.warn(">>> 參數驗證失敗: {}", errorMessage);

        return ApiResponse.<Object>builder()
                .status(400) // 參數錯誤通常用 400
                .message("請求參數有誤：" + errorMessage)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 捕捉所有未知的 RuntimeException
     */
    @ExceptionHandler(RuntimeException.class)
    public ApiResponse<Object> handleRuntimeException(RuntimeException e) {
        // 用 log 代替 e.printStackTrace()，更符合生產規範
        log.error(">>> 伺服器運行時異常: ", e);

        return ApiResponse.<Object>builder()
                .status(500)
                .message("伺服器發生意外錯誤：" + e.getMessage())
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 處理空指標異常
     */
    @ExceptionHandler(NullPointerException.class)
    public ApiResponse<Object> handleNullPointer(NullPointerException e) {
        log.error(">>> 發生 NPE: ", e);
        return ApiResponse.<Object>builder()
                .status(400)
                .message("資料處理異常，請檢查請求內容是否完整")
                .timestamp(System.currentTimeMillis())
                .build();
    }
}