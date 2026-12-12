package ru.moipis.workflow.old.statemachine.event.record;

/** Курсовая работа. Пользователь-инициатор события, от имени которого движок проверяет права. */
public record InitiatorContext(String userId) {
}
