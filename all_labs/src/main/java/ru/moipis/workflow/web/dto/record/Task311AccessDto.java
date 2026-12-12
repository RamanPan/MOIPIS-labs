package ru.moipis.workflow.web.dto.record;

import java.util.List;
import java.util.Set;

/** Лабораторная 3-1-1. Доступность запуска и действий заказа для выбранного пользователя. */
public record Task311AccessDto(String stateId, boolean canStart, String startBlockedReason,
                               List<ActionDto> availableActions, List<StateActionDto> stateActions,
                               boolean canEditParameters, Set<String> editableParameterIds) {
}
