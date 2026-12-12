package ru.moipis.workflow.old.statemachine.handler;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.old.statemachine.event.record.Event;

@FunctionalInterface
public interface EventHandler {

    JsonNode handle(Event event);
}
