package ru.moipis.workflow.engine.record;

import ru.moipis.workflow.engine.CoordinationSession;

import java.util.List;

/** Лабораторные 3-1-1, 3-1-2 и 3-2. Проверенные объекты сценария и созданный для них сеанс. */
public record OpenedScenario(List<ConfiguredObject> objects, CoordinationSession session) {}
