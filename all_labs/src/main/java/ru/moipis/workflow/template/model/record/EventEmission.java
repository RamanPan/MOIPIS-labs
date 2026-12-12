package ru.moipis.workflow.template.model.record;

/** Лабораторные 3-1-2 и 3-2. Правило отправки события получателю по связи после перехода. */
public record EventEmission(String event, String recipientLink) {
    public EventEmission {
        if (event == null || event.isBlank() || recipientLink == null || recipientLink.isBlank()) {
            throw new IllegalArgumentException("Event emission requires an event and a recipient link");
        }
    }
}
