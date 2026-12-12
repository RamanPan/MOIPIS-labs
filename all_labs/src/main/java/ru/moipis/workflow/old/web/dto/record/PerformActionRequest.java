package ru.moipis.workflow.old.web.dto.record;

/** Курсовая работа. HTTP-запрос на выполнение действия над заказом от имени пользователя. */
public record PerformActionRequest(String userId, String actionId) { }
