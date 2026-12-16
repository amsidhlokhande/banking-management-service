package com.amsidh.mvc.account.dto;

import java.util.List;

/**
 * Paginated collection response wrapper.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
}
