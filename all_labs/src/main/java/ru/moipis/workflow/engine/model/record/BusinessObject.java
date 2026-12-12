package ru.moipis.workflow.engine.model.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/** Курсовая работа. Сохраняемый объект с параметрами, текущим этапом и ссылкой на шаблон. */
public record BusinessObject(
        String id,
        String classId,
        String stateId,
        Map<String, JsonNode> parameters,
        String templateId
) {
}
