package ru.moipis.workflow.old.engine.model.record;

import java.util.List;
import java.util.Set;

/** Курсовая работа. Доступные пользователю действия и редактируемые параметры для текущего этапа. */
public record WorkflowAccess(String stateId, List<String> availableActionIds,
                             boolean canEditParameters, Set<String> editableParameterIds) {
    public WorkflowAccess {
        availableActionIds = List.copyOf(availableActionIds);
        editableParameterIds = Set.copyOf(editableParameterIds);
    }
}
