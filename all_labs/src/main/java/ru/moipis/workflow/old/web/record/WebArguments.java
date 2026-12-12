package ru.moipis.workflow.old.web.record;

import java.nio.file.Path;

/** Курсовая работа. Разобранные аргументы запуска веб-приложения с путём к хранилищу и портом. */
public record WebArguments(Path storePath, int port) {
}
