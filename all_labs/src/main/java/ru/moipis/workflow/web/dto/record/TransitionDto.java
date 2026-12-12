package ru.moipis.workflow.web.dto.record;

/** Курсовая работа и лабораторная 3-1-1. Ребро графа процесса с действием и направлением перехода. */
public record TransitionDto(String from, String action, String to, String actionTitle) { }
