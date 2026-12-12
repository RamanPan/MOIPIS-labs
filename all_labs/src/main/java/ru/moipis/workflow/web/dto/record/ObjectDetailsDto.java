package ru.moipis.workflow.web.dto.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

/** Курсовая работа и лабораторная 3-1-1. Данные карточки заказа, включая параметры и описание текущего этапа. */
public record ObjectDetailsDto(String id, String classId, String classTitle, String stateId,
                               String stateTitle, String templateId, Map<String, JsonNode> parameters,
                               List<ParameterDto> parameterDefinitions) { }
