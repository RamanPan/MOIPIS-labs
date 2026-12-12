package ru.moipis.workflow.old.demo.record;

import java.nio.file.Path;
import java.util.List;

/** Курсовая работа. Результаты консольной демонстрации заказов и путь к сохранённому хранилищу. */
public record DemoResult(Path storePath, String officeId, String standardId, List<Boolean> officeBranches,
              List<Boolean> standardBranches, String dynamicState) {
}
