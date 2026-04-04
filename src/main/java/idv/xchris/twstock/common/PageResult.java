package idv.xchris.twstock.common;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PageResult<T> {
    private List<T> content;
    private long total;
    private int page;
    private int size;
    private Integer totalPages; // 💡 新增：總頁數
    // 靜態輔助方法：自動計算總頁數
    public static <T> PageResult<T> of(List<T> content, int page, int size, long total) {
        // 預防 size 為 0 導致計算錯誤
        int totalPages = (size > 0) ? (int) Math.ceil((double) total / size) : 0;
        return PageResult.<T>builder()
                .content(content)
                .page(page)
                .size(size)
                .total(total)
                .totalPages(totalPages)
                .build();
    }
}
