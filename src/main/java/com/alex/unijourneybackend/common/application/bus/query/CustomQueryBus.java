package com.alex.unijourneybackend.common.application.bus.query;


import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.aop.support.AopUtils;
import org.springframework.core.ResolvableType;
import org.springframework.stereotype.Component;

@Component
public class CustomQueryBus implements QueryBus {

    private final Map<Class<?>, QueryHandler<?, ?>> handlers;

    public CustomQueryBus(List<QueryHandler<?, ?>> handlerList) {
        this.handlers = handlerList
            .stream()
            .collect(Collectors.toMap(this::resolveQueryType, Function.identity()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R> R dispatch(Query<R> query) {
        QueryHandler<Query<R>, R> handler =
            (QueryHandler<Query<R>, R>) handlers.get(query.getClass());

        if (handler == null)
            throw new IllegalStateException("No handler for " + query.getClass());

        return handler.handle(query);
    }

    private Class<?> resolveQueryType(QueryHandler<?, ?> handler) {
        Class<?> queryType = ResolvableType
            .forClass(AopUtils.getTargetClass(Objects.requireNonNull(handler)))
            .as(QueryHandler.class)
            .getGeneric(0)
            .resolve();

        if (queryType == null)
            throw new IllegalStateException("Cannot resolve query type for " + handler.getClass());

        return queryType;
    }


}
