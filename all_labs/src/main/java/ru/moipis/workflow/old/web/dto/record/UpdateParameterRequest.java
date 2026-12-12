package ru.moipis.workflow.old.web.dto.record;

import com.fasterxml.jackson.databind.JsonNode;

/** Курсовая работа. HTTP-запрос на изменение значения параметра заказа от имени пользователя. */
public record UpdateParameterRequest(String userId, JsonNode value) { }
