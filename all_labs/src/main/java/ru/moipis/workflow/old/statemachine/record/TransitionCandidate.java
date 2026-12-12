package ru.moipis.workflow.old.statemachine.record;

import ru.moipis.workflow.template.model.record.StateDefinition;
import ru.moipis.workflow.template.model.record.TransitionDefinition;

/** Курсовая работа. Возможный переход автомата и его целевой этап до проверки условия. */
public record TransitionCandidate(TransitionDefinition definition, StateDefinition target) {
}
