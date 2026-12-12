package ru.moipis.workflow.old.web.dto.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;

/** Курсовая работа. Строка истории в карточке заказа с именем исполнителя и деталями операции. */
public record HistoryEntryDto(String id, String objectId, String userId, String userName,
                              Instant timestamp, String operation, JsonNode details) { }
