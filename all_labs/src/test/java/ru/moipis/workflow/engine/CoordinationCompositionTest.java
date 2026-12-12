package ru.moipis.workflow.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.moipis.workflow.engine.model.record.CompositionDefinition;
import ru.moipis.workflow.engine.model.record.CompositionSlot;
import ru.moipis.workflow.engine.record.ConfiguredObject;
import ru.moipis.workflow.engine.record.CoordinationScenario;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CoordinationCompositionTest {
    @TempDir Path temp;

    @Test
    void validatesCountClassExclusiveOwnershipOrdinaryLinksAndCycles() throws Exception {
        var demo = CoordinationScenario.demo();
        var order = new ConfiguredObject("parent", "order", Map.of(), Map.of());
        var company = new ConfiguredObject("child", "company", Map.of(), Map.of());
        var other = new ConfiguredObject("other", "order", Map.of(), Map.of());
        var slot = new CompositionSlot("child", "order", "company", 1);
        var classes = new ru.moipis.workflow.catalog.CatalogService(demo.catalog().classes());
        var objects = Map.of("parent", order, "child", company);
        var correct = new CompositionDefinition(List.of(slot), Map.of("parent", Map.of("child", List.of("child"))));
        var valid = new CompositionIndex(correct, objects, classes);
        assertEquals(List.of("parent"), valid.targets(company, "owner"));
        assertEquals(List.of("child"), valid.targets(order, "child"));
        for (var targets : List.of(List.<String>of(), List.of("parent"), List.of("unknown"), List.of("child", "child"))) {
            var invalid = new CompositionDefinition(List.of(slot), Map.of("parent", Map.of("child", targets)));
            assertThrows(IllegalArgumentException.class, () -> new CompositionIndex(invalid, objects, classes));
        }
        var duplicated = new CompositionDefinition(List.of(slot), Map.of("parent", Map.of("child", List.of("child")),
                "other", Map.of("child", List.of("child"))));
        assertThrows(IllegalArgumentException.class,
                () -> new CompositionIndex(duplicated, Map.of("parent", order, "child", company, "other", other), classes));
        var shadow = new ConfiguredObject("child", "company", Map.of(), Map.of("owner", List.of("parent")));
        assertThrows(IllegalArgumentException.class,
                () -> new CompositionIndex(correct, Map.of("parent", order, "child", shadow), classes));
        var cycleSlot = new CompositionSlot("child", "order", "order", 1);
        var cycle = new CompositionDefinition(List.of(cycleSlot), Map.of("parent", Map.of("child", List.of("other")),
                "other", Map.of("child", List.of("parent"))));
        assertThrows(IllegalArgumentException.class,
                () -> new CompositionIndex(cycle, Map.of("parent", order, "other", other), classes));
    }

    @Test
    void compositionRejectsUnknownOwner() throws Exception {
        var demo = CoordinationScenario.demo();
        var scenario = new CoordinationScenario(demo.catalog(), demo.objects(), false,
                new CompositionDefinition(List.of(), Map.of("unknown", Map.of())), List.of());
        assertThrows(IllegalArgumentException.class, () -> scenario.open(temp.resolve("journal.jsonl")));
    }
}
