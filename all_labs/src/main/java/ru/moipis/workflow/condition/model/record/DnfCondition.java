package ru.moipis.workflow.condition.model.record;

import java.util.List;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Условие перехода в дизъюнктивной нормальной форме. */
public record DnfCondition(List<List<ConditionLiteral>> groups) {
}
