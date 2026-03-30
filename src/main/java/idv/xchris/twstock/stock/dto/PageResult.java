package idv.xchris.twstock.stock.dto;

import lombok.Data;

import java.util.List;

@Data
public class PageResult<T> {
    private List<T> content;
    private long total;
    private int page;
    private int size;
}
