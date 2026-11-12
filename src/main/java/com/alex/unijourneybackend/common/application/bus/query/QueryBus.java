package com.alex.unijourneybackend.common.application.bus.query;


public interface QueryBus {

    /**
     * Dispatches the given query and returns the result.
     *
     * @param query the query to dispatch
     * @return the result of dispatching the query
     */
    <R> R dispatch(Query<R> query);


}