package ru.moipis.workflow.template.model.record;

import ru.moipis.workflow.condition.model.record.PredicateDefinition;

import java.util.List;
import java.util.Set;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Шаблон процесса с этапами, действиями и правилами перехода. */
public record ProcessTemplate(
        String id,
        String title,
        String classId,
        Set<String> createRoles,
        List<ActionDefinition> actions,
        List<PredicateDefinition> predicates,
        List<StateDefinition> states,
        List<TransitionDefinition> transitions,
        List<EventTransitionDefinition> eventTransitions
) {
    public ProcessTemplate {
        eventTransitions = eventTransitions == null ? List.of() : List.copyOf(eventTransitions);
    }

    public ProcessTemplate(String id, String title, String classId, Set<String> createRoles,
                           List<ActionDefinition> actions, List<PredicateDefinition> predicates,
                           List<StateDefinition> states, List<TransitionDefinition> transitions) {
        this(id, title, classId, createRoles, actions, predicates, states, transitions, List.of());
    }
}
