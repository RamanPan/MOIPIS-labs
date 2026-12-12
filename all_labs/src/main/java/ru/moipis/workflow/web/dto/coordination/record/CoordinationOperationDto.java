package ru.moipis.workflow.web.dto.coordination.record;

/** Лабораторная 3-1-2. Вариант запуска или действия с выбранным исполнителем для веб-панели. */
public record CoordinationOperationDto(String type, String id, String title, String userId, String userName) {}
