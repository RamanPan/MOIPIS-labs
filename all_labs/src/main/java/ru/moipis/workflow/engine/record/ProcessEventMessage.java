package ru.moipis.workflow.engine.record;

/** Лабораторные 3-1-2 и 3-2. Событие между процессами с адресатом и идентификатором исходной команды. */
public record ProcessEventMessage(String id, String parentId, String event, String source, String recipient) {}
