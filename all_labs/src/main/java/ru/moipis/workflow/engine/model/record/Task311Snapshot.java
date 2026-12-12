package ru.moipis.workflow.engine.model.record;

import java.util.List;
import java.util.Map;

/** Лабораторная 3-1-1. Текущие этапы готовых заказов и журнал для выдачи через HTTP. */
public record Task311Snapshot(Map<String, ProcessSnapshot> processes, List<JournalEntry> journal) {}
