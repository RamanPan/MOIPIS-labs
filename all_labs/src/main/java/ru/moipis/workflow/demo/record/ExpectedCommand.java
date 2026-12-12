package ru.moipis.workflow.demo.record;

import ru.moipis.workflow.engine.CoordinationJournal.Outcome;
import ru.moipis.workflow.engine.model.record.CoordinationCommand;

/** Лабораторная 3-2. Команда и ожидаемый результат для воспроизведения учебного журнала ТОиР. */
public record ExpectedCommand(CoordinationCommand command, Outcome expected, String reason) {}
