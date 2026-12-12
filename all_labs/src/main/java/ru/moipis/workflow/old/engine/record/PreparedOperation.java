package ru.moipis.workflow.old.engine.record;

import ru.moipis.workflow.engine.model.record.BusinessObject;
import ru.moipis.workflow.old.statemachine.handler.EventHandler;

/** Курсовая работа. Снимки объекта и данные обработчика для выполнения и фиксации операции движка. */
public record PreparedOperation(BusinessObject before, BusinessObject updated, String userId,
                                 String parameterId, EventHandler handler) {
}
