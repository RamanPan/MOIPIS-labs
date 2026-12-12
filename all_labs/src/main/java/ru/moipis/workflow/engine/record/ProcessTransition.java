package ru.moipis.workflow.engine.record;

import ru.moipis.workflow.template.model.record.EventEmission;

import java.util.List;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Выбранный переход с целевым этапом и порождаемыми событиями. */
public record ProcessTransition(String target, List<EventEmission> emit) {}
