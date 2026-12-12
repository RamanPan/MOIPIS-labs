package ru.moipis.workflow.web.dto.record;

import java.util.Map;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Формат HTTP-ошибки с кодом, сообщением и деталями. */
public record ApiError(String code, String message, Map<String, Object> details) { }
