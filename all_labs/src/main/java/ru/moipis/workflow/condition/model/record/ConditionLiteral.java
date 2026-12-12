package ru.moipis.workflow.condition.model.record;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Ссылка на предикат в ДНФ с признаком отрицания. */
public record ConditionLiteral(String predicateId, boolean negated) {
}
