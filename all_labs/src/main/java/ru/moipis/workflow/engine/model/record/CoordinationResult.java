package ru.moipis.workflow.engine.model.record;

import java.util.List;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Запись исходной команды и записи попыток доставки её событий. */
public record CoordinationResult(JournalEntry command, List<JournalEntry> deliveries) {}
