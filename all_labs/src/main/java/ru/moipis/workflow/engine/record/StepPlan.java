package ru.moipis.workflow.engine.record;

import ru.moipis.workflow.engine.model.record.ParameterChange;
import ru.moipis.workflow.engine.model.record.ProcessSnapshot;

import java.util.List;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Результат подготовки шага до его записи в журнал и применения к сеансу. */
public record StepPlan(ProcessSnapshot after, List<ProcessEventMessage> outgoing,
                ParameterChange change) {}
