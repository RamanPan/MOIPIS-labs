package ru.moipis.workflow.template.model.record;

import ru.moipis.workflow.condition.model.record.DnfCondition;

import java.util.List;

/** Лабораторные 3-1-2 и 3-2. Правило перехода при получении события от связанного процесса. */
public record EventTransitionDefinition(String from, String event, String sourceLink, String to,
                                        DnfCondition condition, List<EventEmission> emit) {
    public EventTransitionDefinition {
        if (event == null || event.isBlank() || sourceLink == null || sourceLink.isBlank()) {
            throw new IllegalArgumentException("Event transition requires an event and a source link");
        }
        emit = emit == null ? List.of() : List.copyOf(emit);
    }
}
