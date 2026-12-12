package ru.moipis.workflow.web.dto.coordination.record;

import java.util.List;
import java.util.Map;

/** Лабораторная 3-1-2. Карточка процесса с текущим этапом, операциями и связями. */
public record CoordinationProcessDto(String id, String classTitle, String title, String stateId, String lastActionId,
                                     List<CoordinationStageDto> states, List<CoordinationOperationDto> operations, Map<String, List<String>> links) {}
