package com.alex.unijourneybackend.common.application.bus.query;


public interface QueryHandler<Q extends Query<R>, R> {

    /**
     * Handles the given query and returns the result.
     *
     * @param query the query to handle
     * @return the result of handling the query
     */
    R handle(Q query);


}
