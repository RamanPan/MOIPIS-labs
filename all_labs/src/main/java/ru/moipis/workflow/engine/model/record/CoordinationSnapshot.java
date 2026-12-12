package ru.moipis.workflow.engine.model.record;

import java.util.List;
import java.util.Map;

/** Лабораторные 3-1-1 и 3-1-2. Состояния всех процессов и журнал, прочитанные из одного снимка сеанса. */
public record CoordinationSnapshot(Map<String, ProcessSnapshot> processes, List<JournalEntry> journal) {}
