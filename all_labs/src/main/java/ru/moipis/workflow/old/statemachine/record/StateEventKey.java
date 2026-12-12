package ru.moipis.workflow.old.statemachine.record;

/** Курсовая работа. Ключ для поиска обработчика по этапу автомата и типу события. */
public record StateEventKey(String stateId, String eventType) {
}
