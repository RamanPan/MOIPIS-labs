package ru.moipis.workflow.old.statemachine.event.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Курсовая работа. Синхронный результат обработки события с этапами до и после обработки. */
public record EventProcessingResult(String previousStateId, String currentStateId, JsonNode handlerResult) {
}
