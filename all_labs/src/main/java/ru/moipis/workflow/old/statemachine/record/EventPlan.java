package ru.moipis.workflow.old.statemachine.record;

import ru.moipis.workflow.old.statemachine.handler.EventHandler;
import ru.moipis.workflow.template.model.record.StateDefinition;

/** Курсовая работа. Подготовленный переход автомата с исходным и целевым этапами и обработчиком. */
public record EventPlan(StateDefinition source, StateDefinition target, EventHandler handler) {
}
