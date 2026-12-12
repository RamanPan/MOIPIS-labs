package ru.moipis.workflow.condition.model.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Описание предиката для проверки условий перехода. */
public record PredicateDefinition(
        String id,
        String title,
        String parameterId,
        String operator,
        JsonNode value,
        String classId,
        RelatedProcess relatedProcess
) {

    public PredicateDefinition(String id, String title, String parameterId, String operator, JsonNode value, String classId) {
        this(id, title, parameterId, operator, value, classId, null);
    }

    public PredicateDefinition(String id, String title, String parameterId, String operator, JsonNode value) {
        this(id, title, parameterId, operator, value, null);
    }
}
