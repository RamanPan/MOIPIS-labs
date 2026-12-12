package ru.moipis.workflow.engine;

import ru.moipis.workflow.catalog.CatalogService;
import ru.moipis.workflow.engine.model.record.CompositionDefinition;
import ru.moipis.workflow.engine.model.record.CompositionSlot;
import ru.moipis.workflow.engine.record.ConfiguredObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CompositionIndex {

    private final Map<String, Map<String, List<String>>> links = new HashMap<>();

    CompositionIndex(CompositionDefinition definition, Map<String, ConfiguredObject> objects, CatalogService classes) {
        if (definition == null) return;
        Map<String, CompositionSlot> slots = new HashMap<>();
        for (CompositionSlot slot : definition.slots()) {
            classes.getClass(slot.ownerClass());
            classes.getClass(slot.nodeClass());
            require(slot.name() != null && !slot.name().isBlank() && !slot.name().equals("owner")
                    && slot.count() >= 0 && slots.putIfAbsent(slot.name(), slot) == null, "Invalid composition slot: " + slot);
        }
        require(objects.keySet().containsAll(definition.owners().keySet()), "Unknown composition owner");
        Map<String, String> parents = new HashMap<>();
        for (var owner : objects.values()) {
            var assigned = definition.owners().getOrDefault(owner.id(), Map.of());
            require(slots.keySet().containsAll(assigned.keySet()), "Unknown slot on " + owner.id());
            for (CompositionSlot slot : slots.values()) {
                var nodes = assigned.getOrDefault(slot.name(), List.of());
                if (!classes.isInstanceOf(owner.classId(), slot.ownerClass())) {
                    require(!assigned.containsKey(slot.name()), "Invalid slot on " + owner.id());
                    continue;
                }
                require(nodes.size() == slot.count(), "Invalid node count for " + owner.id() + "/" + slot.name());
                add(owner, slot.name(), nodes);
                for (String id : nodes) {
                    var node = objects.get(id);
                    require(node != null && classes.isInstanceOf(node.classId(), slot.nodeClass()), "Invalid node: " + id);
                    require(parents.putIfAbsent(id, owner.id()) == null, "Duplicate node or owner: " + id);
                    add(node, "owner", List.of(owner.id()));
                }
            }
        }
        for (String id : parents.keySet()) {
            Set<String> visited = new HashSet<>();
            for (String current = id; current != null; current = parents.get(current)) {
                require(visited.add(current), "Composition cycle at " + current);
            }
        }
    }

    private void add(ConfiguredObject object, String link, List<String> targets) {
        require(!object.links().containsKey(link), "Link conflicts with composition: " + object.id() + "/" + link);
        links.computeIfAbsent(object.id(), ignored -> new HashMap<>()).put(link, List.copyOf(targets));
    }

    Map<String, List<String>> links(ConfiguredObject object) {
        return Map.copyOf(links.getOrDefault(object.id(), Map.of()));
    }

    List<String> targets(ConfiguredObject object, String name) {
        return links.getOrDefault(object.id(), Map.of()).getOrDefault(name, object.linkedObjects(name));
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
