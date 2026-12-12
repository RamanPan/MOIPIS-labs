package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/** Курсовая работа. Запись истории объекта в JSON-хранилище с автором, временем и деталями операции. */
public record HistoryEntry(
        String id,
        String objectId,
        String userId,
        Instant timestamp,
        String operation,
        JsonNode details
) {
}
