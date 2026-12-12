package ru.moipis.workflow.web.dto.record;

import java.time.Instant;

/** Курсовая работа и лабораторная 3-1-1. Строка списка заказов с названием, этапом и временем обновления. */
public record ObjectSummaryDto(String id, String classId, String classTitle, String orderNumber,
                               String displayTitle, String stateId, String stateTitle, Instant updatedAt) { }
