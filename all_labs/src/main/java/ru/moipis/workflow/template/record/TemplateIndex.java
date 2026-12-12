package ru.moipis.workflow.template.record;

import ru.moipis.workflow.template.model.record.ProcessTemplate;

import java.util.Map;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Индекс шаблонов по идентификатору и классу. */
public record TemplateIndex(
                     Map<String, ProcessTemplate> byId,
                     Map<String, ProcessTemplate> byClass
                     ) {
}
