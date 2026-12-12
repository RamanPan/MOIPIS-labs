package ru.moipis.workflow.engine;

import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.NullNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.moipis.workflow.demo.TorDemoApplication;
import ru.moipis.workflow.engine.model.record.CoordinationCommand;
import ru.moipis.workflow.engine.model.record.JournalEntry;
import ru.moipis.workflow.engine.model.record.ProcessSnapshot;
import ru.moipis.workflow.engine.record.ConfiguredObject;
import ru.moipis.workflow.engine.record.CoordinationScenario;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TorScenarioTest {
    @TempDir Path temp;

    @Test
    void checksCurrentNodeValueEvenWhenLastActionIsASuccessfulTest() throws Exception {
        var source = CoordinationScenario.tor();
        var store = source.catalog();
        var templates = store.templates().stream().map(template -> {
            if (!template.classId().equals("motor")) return template;
            var states = template.states().stream().map(state -> state.id().equals("ready")
                    ? new ru.moipis.workflow.template.model.record.StateDefinition(state.id(), state.title(), state.initial(),
                            state.terminal(), state.roles(), java.util.Set.of("insulation"))
                    : state).toList();
            return new ru.moipis.workflow.template.model.record.ProcessTemplate(template.id(), template.title(),
                    template.classId(), template.createRoles(), template.actions(), template.predicates(), states,
                    template.transitions(), template.eventTransitions());
        }).toList();
        var catalog = new ru.moipis.workflow.repository.model.record.StoreData(store.schemaVersion(), store.classes(),
                store.roles(), store.users(), templates, store.objects(), store.history());
        var scenario = new CoordinationScenario(catalog, source.objects(), true, source.composition(), source.metadataFields());
        var session = scenario.open(temp.resolve("live-values.jsonl"));
        for (String id : List.of("НС-704", "ЭД-41", "ПУ-01")) session.start("morozov", id);
        session.action("morozov", "НС-704", "begin");
        session.submit(measurement("НС-704", "temperature", 42));
        session.submit(measurement("ЭД-41", "insulation", 28));
        session.submit(measurement("ПУ-01", "vibration", 2));
        session.action("morozov", "ЭД-41", "test_motor");
        session.action("morozov", "ПУ-01", "test_bearing");
        session.action("morozov", "НС-704", "sign");
        var motorBefore = session.findProcess("ЭД-41").orElseThrow();
        assertEquals(new ProcessSnapshot("ready", "test_motor"), motorBefore);
        session.submit(measurement("ЭД-41", "insulation", 2));
        assertEquals(motorBefore, session.findProcess("ЭД-41").orElseThrow());
        assertEquals("CONDITION_NOT_MET", session.action("egorov", "НС-704", "accept").command().reason());
        session.submit(measurement("ЭД-41", "insulation", 18));
        assertEquals(CoordinationJournal.Outcome.SUCCESS, session.action("egorov", "НС-704", "accept").command().outcome());
    }

    @Test
    void aNullInputValueOverridesTheInheritedDefault() throws Exception {
        var source = CoordinationScenario.tor();
        var objects = source.objects().stream().map(object -> {
            if (!object.id().equals("НС-704")) return object;
            var values = new HashMap<>(object.values());
            values.put("facility", NullNode.instance);
            return new ConfiguredObject(object.id(), object.classId(), values, object.links());
        }).toList();
        var scenario = new CoordinationScenario(source.catalog(), objects, true, source.composition(), source.metadataFields());
        var view = scenario.open(temp.resolve("defaults.jsonl")).view("morozov");
        assertTrue(view.objects().stream().filter(o -> o.id().equals("НС-704"))
                .findFirst().orElseThrow().values().get("facility").isNull());
        assertTrue(view.objects().stream().filter(o -> o.id().equals("КМ-319"))
                .findFirst().orElseThrow().values().get("facility").isTextual());
    }

    @Test
    void temperatureLimitComesFromTheActualSubtypeAndRolesComeFromTheArc() throws Exception {
        var session = CoordinationScenario.tor().open(temp.resolve("subtype.jsonl"));
        for (var ids : List.of(List.of("НС-704", "ЭД-41", "ПУ-01"), List.of("КМ-319", "ЭД-55", "ПУ-08"))) {
            for (var id : ids) assertEquals(CoordinationJournal.Outcome.SUCCESS, session.start("morozov", id).command().outcome());
            String aggregate = ids.getFirst();
            assertEquals("ACCESS_DENIED", session.action("egorov", aggregate, "begin").command().reason());
            var reviewerView = session.view("egorov").objects().stream().filter(o -> o.id().equals(aggregate)).findFirst().orElseThrow();
            assertTrue(reviewerView.actions().isEmpty());
            session.action("morozov", aggregate, "begin");
            for (var command : List.of(measurement(aggregate, "temperature", 61),
                    measurement(ids.get(1), "insulation", 28), measurement(ids.get(2), "vibration", 2))) {
                assertEquals(CoordinationJournal.Outcome.SUCCESS, session.submit(command).command().outcome());
            }
            session.action("morozov", ids.get(1), "test_motor");
            session.action("morozov", ids.get(2), "test_bearing");
            session.action("morozov", aggregate, "sign");
            var acceptance = session.action("egorov", aggregate, "accept").command();
            if (aggregate.equals("НС-704")) {
                assertEquals("CONDITION_NOT_MET", acceptance.reason());
                assertEquals("inspection", acceptance.after());
            } else {
                assertEquals(CoordinationJournal.Outcome.SUCCESS, acceptance.outcome());
                assertEquals("operating", acceptance.after());
            }
        }
    }

    private static CoordinationCommand measurement(String id, String parameter, int value) {
        return new CoordinationCommand("update_parameter", "morozov", id, null, parameter,
                IntNode.valueOf(value), null);
    }

    @Test
    void reproducesFiveRowsAndLinksDeliveriesToTheirCommands() throws Exception {
        var session = CoordinationScenario.tor().open(temp.resolve("journal.jsonl"));
        TorDemoApplication.run(session);
        var snapshot = session.snapshot();
        var byId = new HashMap<String, JournalEntry>();
        for (var entry : snapshot.journal()) {
            if (entry.parentId() != null) assertTrue(byId.containsKey(entry.parentId()));
            byId.put(entry.id(), entry);
        }
        var acceptances = snapshot.journal().stream()
                .filter(e -> "accept".equals(e.actionId()) && e.outcome() == CoordinationJournal.Outcome.SUCCESS).toList();
        assertEquals(List.of("НС-704", "КМ-319", "НС-812", "НС-704", "КМ-319"),
                acceptances.stream().map(JournalEntry::objectId).toList());
        assertEquals(List.of("2026-02-12", "2026-04-19", "2026-07-05", "2026-10-09", "2026-11-20"),
                acceptances.stream().map(e -> e.metadata().get("actualDate").asText()).toList());
        assertTrue(acceptances.stream().allMatch(e -> e.userId().equals("egorov") && e.roles().contains("reviewer")));
        assertTrue(snapshot.journal().stream().anyMatch(e -> "repair_motor".equals(e.actionId())
                && "ilyin".equals(e.userId()) && e.metadata().get("journalRow").asInt() == 2));
        assertTrue(snapshot.journal().stream().anyMatch(e -> "CONDITION_NOT_MET".equals(e.reason())));
        assertTrue(snapshot.journal().stream().anyMatch(e -> e.parameterChange() != null
                && e.parameterChange().after().asDouble() == 6.4));
        for (var accepted : acceptances) assertEquals("operating", snapshot.processes().get(accepted.objectId()).stateId());
    }
}
