package com.alex.unijourneybackend.common.web;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;

/** Paging rules shared by every REST endpoint that returns a list. */
public final class Paging {

    public static final String DEFAULT_PAGE = "0";
    public static final String DEFAULT_SIZE = "20";
    public static final int MAX_SIZE = 100;

    /** Response header carrying the total number of elements when the body is a plain list. */
    public static final String TOTAL_COUNT_HEADER = "X-Total-Count";

    private Paging() {}

    /** Page request from query parameters; the size is capped so a client cannot ask for everything. */
    public static PageQuery of(int page, int size) {
        return new PageQuery(page, Math.min(size, MAX_SIZE));
    }


}
