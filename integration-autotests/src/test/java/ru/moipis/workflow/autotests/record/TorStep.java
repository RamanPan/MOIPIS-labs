package ru.moipis.workflow.autotests.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/** Лабораторная 3-2. HTTP-статус и тело ответа на команду ТОиР в black-box тесте. */
public record TorStep(int status, JsonNode body) {
    public JsonNode command() {
        return body.path("command");
    }

    public List<JsonNode> deliveries() {
        List<JsonNode> deliveries = new ArrayList<>();
        body.path("deliveries").forEach(deliveries::add);
        return deliveries;
    }
}
