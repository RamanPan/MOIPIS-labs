package ru.moipis.workflow.web.record;

/** Лабораторная 3-1-1. HTTP-статус и сообщение для причины отказа в выполнении команды. */
public record CommandFailure(int status, String message) { }
