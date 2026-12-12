package ru.moipis.workflow.web.dto.record;

import java.math.BigDecimal;

/** Курсовая работа и лабораторная 3-1-1. Описание параметра заказа для веб-формы. */
public record ParameterDto(String id, String title, String type, BigDecimal min, BigDecimal max) { }
