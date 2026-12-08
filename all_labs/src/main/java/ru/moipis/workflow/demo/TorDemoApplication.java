package ru.moipis.workflow.demo;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.moipis.workflow.engine.CoordinationJournal.Outcome;
import ru.moipis.workflow.engine.CoordinationScenario;
import ru.moipis.workflow.engine.CoordinationSession;
import ru.moipis.workflow.engine.CoordinationSession.Command;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public final class TorDemoApplication {
    private TorDemoApplication() {}

    private record Expected(Command command, Outcome expected, String reason) {}

    public static void run(CoordinationSession session) throws IOException {
        var mapper = new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
        var resource = "/seed/tor-3-2-commands.json";
        try (var input = Objects.requireNonNull(TorDemoApplication.class.getResourceAsStream(resource), resource)) {
            var commands = mapper.readValue(input, new TypeReference<List<Expected>>() {});
            for (var expected : commands) {
                var result = session.submit(expected.command());
                var entry = result.command();
                if (entry.outcome() != expected.expected() || !Objects.equals(entry.reason(), expected.reason())
                        || result.deliveries().stream().anyMatch(delivery -> delivery.outcome() != Outcome.SUCCESS)) {
                    throw new IllegalStateException("Unexpected result for " + expected + ": " + result);
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        var directory = Files.createDirectories(Path.of("demo", "tor"));
        var journal = Files.createTempDirectory(directory, "run-").resolve("journal.jsonl");
        System.out.println("Journal: " + journal.toAbsolutePath());
        var session = CoordinationScenario.tor().open(journal);
        run(session);
        System.out.println("Audit entries: " + session.snapshot().journal().size());
    }
}
