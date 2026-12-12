package ru.moipis.workflow.engine.model.record;

import java.util.List;

/** Лабораторная 3-2. Согласованный снимок объектов ТОиР и журнала для веб-интерфейса. */
public record CoordinationView(List<CoordinationObjectView> objects, List<JournalEntry> journal) {}
