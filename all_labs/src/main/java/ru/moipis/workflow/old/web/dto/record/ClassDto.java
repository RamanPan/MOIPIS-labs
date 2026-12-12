package ru.moipis.workflow.old.web.dto.record;

/** Курсовая работа. Данные класса и его шаблона для выбора при создании заказа. */
public record ClassDto(String id, String title, String parentId, String templateId) { }
