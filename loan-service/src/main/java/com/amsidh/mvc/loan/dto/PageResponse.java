package com.amsidh.mvc.loan.dto;

import lombok.Builder;

import java.util.List;

/**
 * Paginated response wrapper for list endpoints.
 */
@Builder
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
}
