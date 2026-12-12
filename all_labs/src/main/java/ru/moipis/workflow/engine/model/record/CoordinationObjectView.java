package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.catalog.model.record.ParameterDefinition;
import ru.moipis.workflow.template.model.record.ActionDefinition;
import ru.moipis.workflow.template.model.record.StateDefinition;

import java.util.List;
import java.util.Map;

/** Лабораторная 3-2. Данные объекта ТОиР для карточки с этапом, замерами, связями и доступными действиями. */
public record CoordinationObjectView(String id, String classId, ProcessSnapshot process, StateDefinition state,
                                     Map<String, List<String>> composition,
                                     Map<String, JsonNode> values,
                                     Map<String, ParameterDefinition> parameters,
                                     boolean canStart, List<ActionDefinition> actions,
                                     List<String> editableParameters) {}
