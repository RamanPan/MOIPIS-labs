package ru.moipis.workflow.condition;

import ru.moipis.workflow.condition.model.record.ConditionContext;
import ru.moipis.workflow.condition.model.record.DnfCondition;
import ru.moipis.workflow.condition.model.record.PredicateDefinition;

import java.util.Map;

public interface ConditionEvaluator {

    boolean evaluate(
            DnfCondition condition,
            Map<String, PredicateDefinition> predicates,
            ConditionContext context
    );

    boolean evaluatePredicate(PredicateDefinition predicate, ConditionContext context);
}
