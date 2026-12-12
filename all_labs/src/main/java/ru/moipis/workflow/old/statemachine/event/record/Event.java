package ru.moipis.workflow.old.statemachine.event.record;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.condition.model.record.ConditionContext;

/** Курсовая работа. Входное событие автомата заказа с данными, инициатором и контекстом условия. */
public record Event(String eventType, JsonNode payload, InitiatorContext initiator, ConditionContext context) {

    public Event(String eventType, JsonNode payload, InitiatorContext initiator) {
        this(eventType, payload, initiator, null);
    }
}
