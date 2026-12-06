package ru.moipis.workflow.engine;

import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class CoordinationCommandTest {
    @TempDir Path temp;

    @Test
    void auditFailureKeepsTheLastCommittedStepAndStopsDelivery() throws Exception {
        var journal = new FailingJournal(temp.resolve("delivery.jsonl"));
        var session = CoordinationScenario.tor().open(journal);
        for (String id : java.util.List.of("НС-704", "ЭД-41", "ПУ-01")) {
            session.submit(new CoordinationSession.Command("start", "morozov", id, null, null, null, null));
        }
        var begin = new CoordinationSession.Command("action", "morozov", "НС-704", "begin", null, null, null);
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
        var result = session.submit(new CoordinationSession.Command(
                "update_parameter", "morozov", "НС-704", null, "temperature", IntNode.valueOf(64), null));
        assertEquals(CoordinationJournal.Outcome.SUCCESS, result.command().outcome());
        assertEquals(before, session.findProcess("НС-704"));
        assertTrue(result.deliveries().isEmpty());
        assertEquals("ACCESS_DENIED", session.submit(new CoordinationSession.Command(
                "update_parameter", "egorov", "НС-704", null, "temperature", IntNode.valueOf(42), null)).command().reason());
        assertEquals("INVALID_PARAMETER_TYPE", session.submit(new CoordinationSession.Command(
                "update_parameter", "morozov", "НС-704", null, "temperature",
                JsonNodeFactory.instance.textNode("42"), null)).command().reason());
        var pump = session.view("morozov").objects().stream().filter(o -> o.id().equals("НС-704")).findFirst().orElseThrow();
        assertEquals(64, pump.values().get("temperature").intValue());
        assertEquals(before.orElseThrow(), pump.process());
    }

    private static final class FailingJournal extends CoordinationJournal {
        private final ArrayList<Entry> committed = new ArrayList<>();
        private int failAt = -1;

        private FailingJournal(Path path) throws IOException {
            super(path);
        }

        @Override
        void append(Entry entry) throws IOException {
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
        var result = session.submit(new CoordinationSession.Command(
                "update_parameter", "manager", "missing", null, "amount", IntNode.valueOf(64), metadata));
        assertEquals("UNKNOWN_OBJECT", result.command().reason());
        assertEquals(metadata, result.command().metadata());
        assertTrue(result.deliveries().isEmpty());
        assertEquals(result.command(), session.snapshot().journal().getFirst());
    }
}
