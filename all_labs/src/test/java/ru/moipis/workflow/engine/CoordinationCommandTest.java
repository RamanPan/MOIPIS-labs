package ru.moipis.workflow.engine;

import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.moipis.workflow.engine.model.record.CoordinationCommand;
import ru.moipis.workflow.engine.model.record.JournalEntry;
import ru.moipis.workflow.engine.record.ConfiguredObject;
import ru.moipis.workflow.engine.record.CoordinationScenario;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CoordinationCommandTest {
    @TempDir Path temp;

    @Test
    void plainCoordinationCommandKeepsUndeliveredTailAfterAuditFailure() throws Exception {
        var seed = CoordinationScenario.demo();
        var objects = seed.objects().stream().map(object -> object.id().equals("company-1")
                ? new ConfiguredObject(object.id(), object.classId(), object.values(),
                    Map.of("orders", List.of("order-1", "order-1", "order-1")))
                : object).toList();
        var journal = new FailingJournal(temp.resolve("coordination.jsonl"));
        var session = CoordinationSessionFactory.open(new CoordinationScenario(seed.catalog(), objects), journal);
        session.start("manager", "order-1");
        session.start("reviewer", "company-1");
        session.action("reviewer", "company-1", "approve");
        session.action("manager", "order-1", "submit");

        journal.failAt = 6;
        assertThrows(IOException.class, () -> session.action("reviewer", "company-1", "revise"));
        assertEquals("checking", session.findProcess("company-1").orElseThrow().stateId());
        assertEquals("preparing", session.findProcess("order-1").orElseThrow().stateId());
        assertEquals(6, journal.committed.size());

        journal.failAt = -1;
        var next = session.action("reviewer", "company-1", "approve");
        assertEquals(CoordinationJournal.Outcome.SUCCESS, next.command().outcome());
        assertEquals(1, next.deliveries().size());
        assertEquals(journal.committed.get(4).id(), next.deliveries().getFirst().parentId());
        assertEquals(next.command(), journal.committed.get(6));
        assertEquals(next.deliveries().getFirst(), journal.committed.get(7));
    }

    @Test
    void failedMeasurementAuditLeavesValueUnchangedAndAllowsRetry() throws Exception {
        var journal = new FailingJournal(temp.resolve("measurement.jsonl"));
        var session = CoordinationSessionFactory.open(CoordinationScenario.tor(), journal);
        for (String id : java.util.List.of("НС-704", "ЭД-41", "ПУ-01")) session.start("morozov", id);
        session.action("morozov", "НС-704", "begin");
        var before = session.view("morozov");
        var update = new CoordinationCommand(
                "update_parameter", "morozov", "НС-704", null, "temperature", IntNode.valueOf(64), null);

        journal.failAt = before.journal().size();
        assertThrows(IOException.class, () -> session.submit(update));
        assertEquals(before, session.view("morozov"));

        journal.failAt = -1;
        var change = session.submit(update).command().parameterChange();
        assertEquals("temperature", change.parameterId());
        assertEquals(IntNode.valueOf(64), change.after());
        assertEquals(before.journal().size() + 1, session.snapshot().journal().size());
    }

    @Test
    void auditFailureKeepsTheLastCommittedStepAndStopsDelivery() throws Exception {
        var journal = new FailingJournal(temp.resolve("delivery.jsonl"));
        var session = CoordinationSessionFactory.open(CoordinationScenario.tor(), journal);
        for (String id : java.util.List.of("НС-704", "ЭД-41", "ПУ-01")) {
            session.submit(new CoordinationCommand("start", "morozov", id, null, null, null, null));
        }
        var begin = new CoordinationCommand("action", "morozov", "НС-704", "begin", null, null, null);
        journal.failAt = 3;
        assertThrows(IOException.class, () -> session.submit(begin));
        assertEquals("operating", session.findProcess("НС-704").orElseThrow().stateId());
        assertEquals(3, journal.committed.size());
        journal.failAt = 5;
        assertThrows(IOException.class, () -> session.submit(begin));
        assertEquals("maintenance", session.findProcess("НС-704").orElseThrow().stateId());
        assertEquals("review", session.findProcess("ЭД-41").orElseThrow().stateId());
        assertEquals("ready", session.findProcess("ПУ-01").orElseThrow().stateId());
        assertEquals(journal.committed.get(3).id(), journal.committed.get(4).parentId());
        journal.failAt = -1;
        assertThrows(IOException.class, () -> session.submit(begin));
        assertEquals(5, journal.committed.size());
    }

    @Test
    void updatesPreserveStateAndLastActionAndRejectWrongRoleOrType() throws Exception {
        var session = CoordinationScenario.tor().open(temp.resolve("updates.jsonl"));
        for (String id : java.util.List.of("НС-704", "ЭД-41", "ПУ-01")) session.start("morozov", id);
        session.action("morozov", "НС-704", "begin");
        var before = session.findProcess("НС-704");
        var result = session.submit(new CoordinationCommand(
                "update_parameter", "morozov", "НС-704", null, "temperature", IntNode.valueOf(64), null));
        assertEquals(CoordinationJournal.Outcome.SUCCESS, result.command().outcome());
        assertEquals(before, session.findProcess("НС-704"));
        assertTrue(result.deliveries().isEmpty());
        assertEquals("ACCESS_DENIED", session.submit(new CoordinationCommand(
                "update_parameter", "egorov", "НС-704", null, "temperature", IntNode.valueOf(42), null)).command().reason());
        assertEquals("INVALID_PARAMETER_TYPE", session.submit(new CoordinationCommand(
                "update_parameter", "morozov", "НС-704", null, "temperature",
                JsonNodeFactory.instance.textNode("42"), null)).command().reason());
        var pump = session.view("morozov").objects().stream().filter(o -> o.id().equals("НС-704")).findFirst().orElseThrow();
        assertEquals(64, pump.values().get("temperature").intValue());
        assertEquals(before.orElseThrow(), pump.process());
    }

    private static final class FailingJournal extends CoordinationJournal {
        private final ArrayList<JournalEntry> committed = new ArrayList<>();
        private int failAt = -1;

        private FailingJournal(Path path) throws IOException {
            super(path);
        }

        @Override
        void append(JournalEntry entry) throws IOException {
            if (committed.size() == failAt) throw new IOException("Synthetic audit failure");
            super.append(entry);
            committed.add(entry);
        }
    }

    @Test
    void rejectedMeasurementIsAuditedWithoutDeliveries() throws Exception {
        var scenario = CoordinationScenario.demo();
        var session = scenario.open(temp.resolve("journal.jsonl"));
        var metadata = JsonNodeFactory.instance.objectNode().put("journalRow", 4);
        var result = session.submit(new CoordinationCommand(
                "update_parameter", "manager", "missing", null, "amount", IntNode.valueOf(64), metadata));
        assertEquals("UNKNOWN_OBJECT", result.command().reason());
        assertEquals(metadata, result.command().metadata());
        assertTrue(result.deliveries().isEmpty());
        assertEquals(result.command(), session.snapshot().journal().getFirst());
    }
}
