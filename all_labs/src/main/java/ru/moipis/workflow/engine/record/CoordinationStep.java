package ru.moipis.workflow.engine.record;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.engine.CoordinationJournal.Kind;
import ru.moipis.workflow.engine.model.record.CoordinationCommand;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Внутренние данные команды или попытки доставки события. */
public record CoordinationStep(String id, Kind kind, String objectId, String userId, String action,
                        ProcessEventMessage message, JsonNode command, CoordinationCommand submitted) {
    public CoordinationStep(String id, Kind kind, String objectId, String userId, String action,
                     ProcessEventMessage message, JsonNode command) {
        this(id, kind, objectId, userId, action, message, command, null);
    }
}
