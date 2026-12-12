package ru.moipis.workflow.catalog.model.record;

import java.util.List;

/** Курсовая работа и лабораторные 3-1-1, 3-1-2 и 3-2. Описание класса объекта с родителем и параметрами. */
public record ObjectClassDefinition(
        String id,
        String title,
        String parentId,
        List<ParameterDefinition> parameters
) {
}
