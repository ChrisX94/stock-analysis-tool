package idv.xchris.twstock.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {

    private int status;      // 狀態碼 (200, 404, 500...)
    private String message;  // 訊息說明
    private T data;          // 實際資料內容
    private long timestamp;  // 回應時間戳記 (選配，對前端排錯很有幫助)

    /**
     * 快捷成功方法：帶資料
     */
    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder()
                .status(200)
                .message("Success")
                .data(data)
                .timestamp(System.currentTimeMillis())
                .build();
    }

    /**
     * 快捷失敗方法：自定義狀態碼與訊息
     */
    public static <T> ApiResponse<T> error(int status, String message) {
        return ApiResponse.<T>builder()
                .status(status)
                .message(message)
                .data(null)
                .timestamp(System.currentTimeMillis())
                .build();
    }
}