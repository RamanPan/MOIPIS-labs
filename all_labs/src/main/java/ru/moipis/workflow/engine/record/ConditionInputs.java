package ru.moipis.workflow.engine.record;

import ru.moipis.workflow.condition.model.record.ConditionContext;
import ru.moipis.workflow.condition.model.record.PredicateDefinition;

import java.util.Map;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Индекс предикатов шаблона и данные объекта для вычисления ДНФ. */
public record ConditionInputs(Map<String, PredicateDefinition> predicates, ConditionContext context) {}
