package ru.moipis.workflow.template.model.record;

import ru.moipis.workflow.condition.model.record.DnfCondition;

import java.util.List;
import java.util.Set;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Правило перехода по действию в шаблоне процесса. */
public record TransitionDefinition(
        String from,
        String action,
        String to,
        DnfCondition condition,
        List<EventEmission> emit,
        Set<String> roles
) {
    public TransitionDefinition {
        emit = emit == null ? List.of() : List.copyOf(emit);
        roles = roles == null ? Set.of() : Set.copyOf(roles);
    }

    public TransitionDefinition(String from, String action, String to, DnfCondition condition, List<EventEmission> emit) {
        this(from, action, to, condition, emit, Set.of());
    }

    public TransitionDefinition(String from, String action, String to, DnfCondition condition) {
        this(from, action, to, condition, List.of());
    }
}
