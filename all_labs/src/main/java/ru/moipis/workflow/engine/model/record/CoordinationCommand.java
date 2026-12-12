package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Лабораторная 3-2. Команда запуска, действия или изменения параметра с данными строки журнала ТОиР. */
public record CoordinationCommand(String type, String userId, String objectId, String actionId,
                                  String parameterId, JsonNode value, JsonNode metadata) {}
