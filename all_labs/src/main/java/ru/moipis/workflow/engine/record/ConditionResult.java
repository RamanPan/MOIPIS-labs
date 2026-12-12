package ru.moipis.workflow.engine.record;

import java.util.List;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Итог проверки условия и идентификаторы невыполненных предикатов. */
public record ConditionResult(boolean matches, List<String> failedPredicates) {}
