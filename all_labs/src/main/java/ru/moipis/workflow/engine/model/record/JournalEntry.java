package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.engine.CoordinationJournal.Kind;
import ru.moipis.workflow.engine.CoordinationJournal.Outcome;

import java.util.Set;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Одна строка JSONL-журнала с результатом команды или доставки события. */
public record JournalEntry(String id, String timestamp, Kind kind, String objectId, String userId, String actionId,
                           String eventName, String sourceId, String recipientId, String parentId,
                           String before, String after, Outcome outcome, String reason,
                           @JsonInclude(JsonInclude.Include.NON_NULL) JsonNode command,
                           @JsonInclude(JsonInclude.Include.NON_NULL) String explanation,
                           @JsonInclude(JsonInclude.Include.NON_NULL) JsonNode metadata,
                           @JsonInclude(JsonInclude.Include.NON_NULL) ParameterChange parameterChange,
                           @JsonInclude(JsonInclude.Include.NON_NULL) Set<String> roles) {}
