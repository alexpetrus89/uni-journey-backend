package com.alex.unijourneybackend.common.application.bus.command;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.core.ResolvableType;


/**
 * Bus di dispatch: trova l'handler per classe del comando e lo invoca.
 * Non e' un bean da solo: viene avvolto dai decorator in {@code CommandBusConfiguration}.
 */
public class CustomCommandBus implements CommandBus {

    private final Map<Class<?>, CommandHandler<?, ?>> handlers;

    public CustomCommandBus(List<CommandHandler<?, ?>> handlerList) {
        this.handlers = handlerList
            .stream()
            .collect(Collectors.toMap(this::resolveCommandType, Function.identity()));
    }


    @Override
    @SuppressWarnings("unchecked")
    public <R> R dispatch(Command<R> command) {
        CommandHandler<Command<R>, R> handler =
            (CommandHandler<Command<R>, R>) handlers.get(command.getClass());

        if (handler == null)
            throw new IllegalStateException("No handler for " + command.getClass());

        return handler.handle(command);
    }


    private Class<?> resolveCommandType(CommandHandler<?, ?> handler) {
        Class<?> commandType =  ResolvableType
            .forClass(handler.getClass())
            .as(CommandHandler.class)
            .getGeneric(0)
            .resolve();

        if (commandType == null)
            throw new IllegalStateException("Cannot resolve command type for " + handler.getClass());

        return commandType;
    }


}
