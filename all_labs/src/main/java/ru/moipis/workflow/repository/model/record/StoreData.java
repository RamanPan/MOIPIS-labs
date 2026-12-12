package ru.moipis.workflow.repository.model.record;

import ru.moipis.workflow.catalog.model.UserDefinition;
import ru.moipis.workflow.catalog.model.record.ObjectClassDefinition;
import ru.moipis.workflow.catalog.model.record.RoleDefinition;
import ru.moipis.workflow.engine.model.record.BusinessObject;
import ru.moipis.workflow.engine.model.record.HistoryEntry;
import ru.moipis.workflow.template.model.record.ProcessTemplate;

import java.util.List;

/** лабораторные 3-1-1, 3-1-2 и 3-2. Общий формат JSON-каталога, включающий объекты и историю для курсовой. */
public record StoreData(
        int schemaVersion,
        List<ObjectClassDefinition> classes,
        List<RoleDefinition> roles,
        List<UserDefinition> users,
        List<ProcessTemplate> templates,
        List<BusinessObject> objects,
        List<HistoryEntry> history
) {
}
