package ru.moipis.workflow.old.web.dto.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

/** Курсовая работа. HTTP-запрос на создание объекта указанного класса с начальными параметрами. */
public record CreateObjectRequest(String userId, String classId, Map<String, JsonNode> parameters) { }
