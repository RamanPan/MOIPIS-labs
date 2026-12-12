package ru.moipis.workflow.autotests.utils.record;

import java.util.List;

/** Курсовая работа. Код выхода и вывод веб-сервера для тестов отказа при запуске. */
public record StartupFailure(int exitCode, List<String> output) {
}
