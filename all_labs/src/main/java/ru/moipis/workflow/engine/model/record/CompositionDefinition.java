package ru.moipis.workflow.engine.model.record;

import java.util.List;
import java.util.Map;

/** Лабораторная 3-2. Описание состава оборудования и распределения узлов по агрегатам. */
public record CompositionDefinition(List<CompositionSlot> slots, Map<String, Map<String, List<String>>> owners) {}
