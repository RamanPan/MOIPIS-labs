package ru.moipis.workflow.old.web.dto.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Курсовая работа. HTTP-ответ на действие или изменение параметра с результатом обработки. */
public record ActionResultDto(String previousStateId, String currentStateId, JsonNode handlerResult) { }
