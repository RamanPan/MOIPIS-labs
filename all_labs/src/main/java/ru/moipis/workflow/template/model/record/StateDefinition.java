package ru.moipis.workflow.template.model.record;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Set;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Описание этапа процесса, его ролей и правил редактирования. */
public record StateDefinition(
        String id,
        String title,
        boolean initial,
        @JsonProperty("final") boolean terminal,
        Set<String> roles,
        ParameterEditPolicy editParameters
) {
    public StateDefinition {
        editParameters = editParameters == null ? new ParameterEditPolicy(false, Set.of()) : editParameters;
    }

    public StateDefinition(String id, String title, boolean initial, boolean terminal,
                           Set<String> roles, Set<String> editParameters) {
        this(id, title, initial, terminal, roles,
                new ParameterEditPolicy(false, editParameters == null ? Set.of() : editParameters));
    }

    public StateDefinition(String id, String title, boolean initial, boolean terminal,
                           Set<String> roles, boolean editParameters) {
        this(id, title, initial, terminal, roles, new ParameterEditPolicy(editParameters, Set.of()));
    }
}
