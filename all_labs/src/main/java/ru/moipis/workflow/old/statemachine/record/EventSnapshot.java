package ru.moipis.workflow.old.statemachine.record;

import ru.moipis.workflow.old.statemachine.handler.EventCommitter;
import ru.moipis.workflow.old.statemachine.handler.EventHandler;
import ru.moipis.workflow.old.statemachine.handler.EventPreparer;
import ru.moipis.workflow.template.model.record.StateDefinition;

import java.util.List;

/** Курсовая работа. Снимок этапа, обработчиков и кандидатов на переход для обработки события. */
public record EventSnapshot(StateDefinition source, EventHandler handler, List<TransitionCandidate> transitions,
                             EventPreparer preparer, EventCommitter committer) {
}
