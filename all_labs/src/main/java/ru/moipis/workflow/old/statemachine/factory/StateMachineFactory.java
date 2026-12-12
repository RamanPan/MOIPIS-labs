package ru.moipis.workflow.old.statemachine.factory;

import ru.moipis.workflow.condition.ConditionEvaluator;
import ru.moipis.workflow.old.statemachine.StateMachine;
import ru.moipis.workflow.statemachine.factory.record.StateMachineConfiguration;

public interface StateMachineFactory {

    StateMachine create(String initialStateId);

    StateMachine create(StateMachineConfiguration configuration, ConditionEvaluator evaluator);
}
