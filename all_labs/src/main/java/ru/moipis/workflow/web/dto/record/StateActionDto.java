package ru.moipis.workflow.web.dto.record;

/** Лабораторная 3-1-1. Действие текущего этапа с признаком доступности по роли. */
public record StateActionDto(String id, String title, boolean allowedByRole) { }
