package ru.moipis.workflow.web.dto.coordination.record;

/** Лабораторная 3-1-2. HTTP-запрос на запуск процесса заказа или заказчика либо выполнение действия. */
public record CoordinationCommandRequest(String type, String userId, String objectId, String actionId) {}
