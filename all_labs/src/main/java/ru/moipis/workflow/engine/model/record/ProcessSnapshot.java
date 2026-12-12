package ru.moipis.workflow.engine.model.record;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Текущий этап объекта и последнее успешное пользовательское действие. */
public record ProcessSnapshot(String stateId, String lastActionId) {}
