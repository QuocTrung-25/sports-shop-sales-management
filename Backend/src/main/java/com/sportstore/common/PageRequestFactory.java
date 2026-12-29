package com.sportstore.common;

import java.util.Set;

import com.sportstore.config.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

public final class PageRequestFactory {

    private static final int MAX_PAGE_SIZE = 50;

    private PageRequestFactory() {
    }

    public static Pageable create(int page, int size, String sortBy, String direction,
                                  String defaultSort, Set<String> allowedSorts) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Số trang không được âm.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Kích thước trang phải từ 1 đến 50.");
        }

        String property = sortBy == null || sortBy.isBlank() ? defaultSort : sortBy.trim();
        if (!allowedSorts.contains(property)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Trường sắp xếp không hợp lệ.");
        }

        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction == null ? "desc" : direction.trim());
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chiều sắp xếp không hợp lệ.");
        }
        Sort sort = Sort.by(sortDirection, property);
        if (!"id".equals(property) && allowedSorts.contains("id")) {
            sort = sort.and(Sort.by(sortDirection, "id"));
        }
        return PageRequest.of(page, size, sort);
    }
}
