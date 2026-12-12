package ru.moipis.workflow.autotests.utils.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Лабораторная 3-1-2. Ввод, консольный вывод и записи журнала за одну команду в black-box тесте.
 * Первая запись относится к команде, остальные описывают попытки доставки её событий.
 */
public record CoordinationConsoleStep(String input, List<String> console, List<JsonNode> entries) {
    public JsonNode command() {
        return entries.getFirst();
    }

    public List<JsonNode> deliveries() {
        return entries.subList(1, entries.size());
    }
}
