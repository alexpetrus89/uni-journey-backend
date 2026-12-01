package com.alex.unijourneybackend.common.domain.pagination;

import org.springframework.lang.NonNull;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

public class PageQuery {

    private static final int UNPAGED_SIZE = Integer.MAX_VALUE;

    private final int page;
    private final int size;

    public PageQuery(int page, int size) {
        if (page < 0) throw new DomainValidationException("page must be non negative");
        if (size <= 0) throw new DomainValidationException("size must be positive");

        this.page = page;
        this.size = size;
    }

    @NonNull
    public static PageQuery unpaged() {
        return new PageQuery(0, UNPAGED_SIZE);
    }

    public int page() { return page; }
    public int size() { return size; }

}
