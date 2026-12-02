package com.alex.unijourneybackend.common.web.hateoas;

import java.util.List;
import java.util.function.IntFunction;

import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;

/** Builds HAL pages with self/first/prev/next/last links from a PageQuery + total. */
public final class PagedModels {

    private PagedModels() {}

    /**
     * @param pageLink link to a given page number, keeping every other query parameter
     *                 (e.g. {@code p -> linkTo(methodOn(C.class).list(null, filter, p, size)).withSelfRel()})
     */
    public static <T> PagedModel<T> of(List<T> content, PageQuery page, long totalElements, IntFunction<Link> pageLink) {

        long totalPages = totalElements == 0 ? 0 : (totalElements + page.size() - 1) / page.size();

        PagedModel<T> model = PagedModel.of(content, new PagedModel.PageMetadata(page.size(), page.page(), totalElements, totalPages));

        model.add(pageLink.apply(page.page()).withSelfRel());

        if (totalPages > 0) {
            model.add(pageLink.apply(0).withRel(IanaLinkRelations.FIRST));
            model.add(pageLink.apply((int) totalPages - 1).withRel(IanaLinkRelations.LAST));
        }

        if (page.page() > 0)
            model.add(pageLink.apply(page.page() - 1).withRel(IanaLinkRelations.PREV));

        if (page.page() + 1 < totalPages)
            model.add(pageLink.apply(page.page() + 1).withRel(IanaLinkRelations.NEXT));

        return model;
    }


}
