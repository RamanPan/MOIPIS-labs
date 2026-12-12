package ru.moipis.workflow.old.statemachine.handler;

import ru.moipis.workflow.old.statemachine.event.record.Event;
import ru.moipis.workflow.template.model.record.StateDefinition;

@FunctionalInterface
public interface EventPreparer {
    Event prepare(Event event, StateDefinition currentState);
}
