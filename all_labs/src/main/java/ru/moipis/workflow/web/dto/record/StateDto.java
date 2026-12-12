package ru.moipis.workflow.web.dto.record;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Курсовая работа и лабораторная 3-1-1. Узел графа с этапом, признаками начального и конечного состояния и условиями редактирования. */
public record StateDto(String id, String title, boolean initial,
                       @JsonProperty("final") boolean terminal, Object editParameters) { }
