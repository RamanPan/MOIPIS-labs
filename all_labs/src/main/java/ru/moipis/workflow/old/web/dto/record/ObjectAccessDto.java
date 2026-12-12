package ru.moipis.workflow.old.web.dto.record;

import ru.moipis.workflow.web.dto.record.ActionDto;

import java.util.List;
import java.util.Set;

/** Курсовая работа. Действия и параметры, доступные выбранному пользователю в карточке заказа. */
public record ObjectAccessDto(String stateId, boolean canEditParameters, Set<String> editableParameterIds,
                              List<ActionDto> availableActions) { }
