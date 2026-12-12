package ru.moipis.workflow.engine.model.record;

import java.util.List;

/** Лабораторная 3-2. Описание поля из учебного журнала, которое заполняется при выполнении заданных действий. */
public record MetadataField(String id, String title, String type, List<String> actions) {}
