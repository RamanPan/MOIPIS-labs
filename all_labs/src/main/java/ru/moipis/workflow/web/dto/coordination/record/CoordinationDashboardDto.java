package ru.moipis.workflow.web.dto.coordination.record;

import ru.moipis.workflow.engine.model.record.JournalEntry;

import java.util.List;

/** Лабораторная 3-1-2. HTTP-снимок карточек обоих процессов и общего журнала. */
public record CoordinationDashboardDto(List<CoordinationProcessDto> processes, List<JournalEntry> journal) {}
