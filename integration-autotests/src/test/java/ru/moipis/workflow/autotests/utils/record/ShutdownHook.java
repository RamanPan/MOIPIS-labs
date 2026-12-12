package ru.moipis.workflow.autotests.utils.record;

import org.junit.jupiter.api.extension.ExtensionContext;
import ru.moipis.workflow.autotests.utils.WorkflowServerProcess;

/** Курсовая работа. Останавливает общий веб-сервер после завершения набора black-box тестов. */
public record ShutdownHook(
        WorkflowServerProcess process) implements ExtensionContext.Store.CloseableResource, AutoCloseable {
    @Override
    public void close() {
        process.close();
    }
}
