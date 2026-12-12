package ru.moipis.workflow.engine;

import ru.moipis.workflow.catalog.CatalogService;
import ru.moipis.workflow.engine.record.ConfiguredObject;
import ru.moipis.workflow.engine.record.CoordinationScenario;
import ru.moipis.workflow.engine.record.OpenedScenario;
import ru.moipis.workflow.template.TemplateCatalogService;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CoordinationSessionFactory {
    private CoordinationSessionFactory() {}

    public static CoordinationSession open(CoordinationScenario scenario, Path log) throws IOException {
        return open(scenario, new CoordinationJournal(log));
    }

    static CoordinationSession open(CoordinationScenario scenario, CoordinationJournal journal) throws IOException {
        return open(scenario, journal, false).session();
    }

    public static Task311Commands openTask311(CoordinationScenario scenario, Path log) throws IOException {
        var journal = new CoordinationJournal(log);
        var opened = open(scenario, journal, true);
        return new Task311Commands(scenario.catalog(), opened.objects(), opened.session(), journal);
    }

    /**
     * Собирает каталог и проверяет шаблоны, типы параметров, ID объектов и их связи.
     */
    private static OpenedScenario open(CoordinationScenario scenario, CoordinationJournal journal, boolean task311) throws IOException {
        CatalogService classes = new CatalogService(scenario.catalog().classes());
        var templates = TemplateCatalogService.getTemplates(classes, scenario.catalog(), task311);
        boolean applyDefaults = task311 || scenario.inheritTemplates();
        boolean detailedAudit = scenario.inheritTemplates() || scenario.composition() != null || !scenario.metadataFields().isEmpty();
        if (task311) {
            for (var template : templates) {
                if (!template.eventTransitions().isEmpty()
                        || template.transitions().stream().anyMatch(t -> !t.emit().isEmpty())
                        || template.predicates().stream().anyMatch(p -> p.relatedProcess() != null)) {
                    throw new IllegalArgumentException("Process coordination requires the coordination profile");
                }
            }
        }
        Map<String, ConfiguredObject> indexed = new LinkedHashMap<>();
        for (ConfiguredObject source : scenario.objects()) {
            ConfiguredObject object = source;
            var parameters = classes.getEffectiveParameters(object.classId());
            if (applyDefaults) {
                var values = ParameterValues.copy(source.values());
                parameters.forEach((id, definition) -> {
                    if (definition.defaultValue() != null) {
                        ParameterValues.validate(id, definition.defaultValue(), parameters);
                        // Значение по умолчанию действует только при отсутствии ключа. Явный null сохраняется.
                        if (!values.containsKey(id)) {
                            values.put(id, definition.defaultValue());
                        }
                    }
                });
                object = new ConfiguredObject(source.id(), source.classId(), values, source.links());
            }
            object.values().forEach((id, value) -> ParameterValues.validate(id, value, parameters));
            if (indexed.putIfAbsent(object.id(), object) != null) {
                throw new IllegalArgumentException("Duplicate object: " + object.id());
            }
        }
        for (ConfiguredObject object : indexed.values()) {
            object.links().forEach((link, targets) -> {
                if (link.isBlank() || !indexed.keySet().containsAll(targets)) {
                    throw new IllegalArgumentException("Invalid link " + link + " on " + object.id());
                }
            });
        }
        var compositionIndex = new CompositionIndex(scenario.composition(), indexed, classes);
        var effectiveTemplates = TemplateCatalogService.templatesByClass(classes, templates,
                scenario.catalog().classes().stream().map(c -> c.id()).toList(), scenario.inheritTemplates());
        return new OpenedScenario(List.copyOf(indexed.values()),
                new CoordinationSession(indexed, scenario.catalog().users(), classes, effectiveTemplates, journal, task311,
                        compositionIndex, detailedAudit));
    }
}
