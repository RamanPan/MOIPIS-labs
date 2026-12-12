package ru.moipis.workflow.old.statemachine.event.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Курсовая работа. Результат события из очереди с этапами до и после обработки и ответом обработчика. */
public record EventResult(String previousStateId, String currentStateId, JsonNode handlerResult) {
}
