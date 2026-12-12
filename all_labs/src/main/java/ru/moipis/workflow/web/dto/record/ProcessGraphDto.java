package ru.moipis.workflow.web.dto.record;

import java.util.List;

/** Курсовая работа и лабораторная 3-1-1. Граф шаблона процесса с выделением текущего этапа заказа. */
public record ProcessGraphDto(String templateId, String templateTitle, String currentStateId,
                              List<StateDto> states, List<TransitionDto> transitions) {
}
