package idv.xchris.twstock.util;

import java.util.ArrayList;
import java.util.List;

public class PageUtils {
    public static <T> List<T> getPagedList(List<T> list, Integer page, Integer size) {
        if (list == null || list.isEmpty() || size <= 0) {
            return new ArrayList<>();
        }

        int total = list.size();
        int currentPage = (page == null || page < 1) ? 0 : page - 1;

        int fromIndex = Math.min(currentPage * size, total);
        int toIndex = Math.min(fromIndex + size, total);

        return list.subList(fromIndex, toIndex);
    }
}
