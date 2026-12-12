package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Лабораторная 3-2. Старое и новое значения параметра для записи изменения в журнал ТОиР. */
public record ParameterChange(String parameterId, JsonNode before, JsonNode after) {}
