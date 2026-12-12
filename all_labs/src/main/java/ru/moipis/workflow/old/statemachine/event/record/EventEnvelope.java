package ru.moipis.workflow.old.statemachine.event.record;

import java.util.concurrent.CompletableFuture;

/** Курсовая работа. Элемент очереди автомата со входным событием и будущим результатом. */
public record EventEnvelope(Event event, CompletableFuture<EventResult> future) {
}
