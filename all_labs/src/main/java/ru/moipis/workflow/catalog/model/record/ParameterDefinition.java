package ru.moipis.workflow.catalog.model.record;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Тип параметра, его допустимые границы и значение по умолчанию. */
public record ParameterDefinition(
        String id,
        String title,
        String type,
        BigDecimal min,
        BigDecimal max,
        @JsonProperty("default") @JsonInclude(JsonInclude.Include.NON_NULL) JsonNode defaultValue
) {
    public ParameterDefinition(String id, String title, String type, BigDecimal min, BigDecimal max) {
        this(id, title, type, min, max, null);
    }
}
