package ru.moipis.workflow.old.statemachine.handler;

import ru.moipis.workflow.old.statemachine.event.record.Event;

@FunctionalInterface
public interface TransitionGuard {

    boolean test(Event event);
}
