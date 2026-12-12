package ru.moipis.workflow.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.moipis.workflow.engine.record.CoordinationScenario;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TorWebIntegrationTest {
    @TempDir Path temp;

    @Test
    void exposesSnapshotCommandRejectionAndDownload() throws Exception {
        try (var app = TorWebApplication.start(CoordinationScenario.tor(), temp.resolve("journal.jsonl"), 0);
             var http = HttpClient.newHttpClient()) {
            var base = URI.create("http://127.0.0.1:" + app.port() + "/api/tor");
            var view = http.send(HttpRequest.newBuilder(URI.create(base + "?userId=morozov")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, view.statusCode());
            assertEquals(9, WebServerFactory.jsonMapper().readTree(view.body()).get("objects").size());
            String command = """
                    {"type":"start","userId":"egorov","objectId":"НС-704","metadata":{"journalRow":1}}
                    """;
            var response = http.send(HttpRequest.newBuilder(URI.create(base + "/commands"))
                    .POST(HttpRequest.BodyPublishers.ofString(command)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(403, response.statusCode());
            assertEquals("ACCESS_DENIED", WebServerFactory.jsonMapper().readTree(response.body()).at("/command/reason").asText());
            var download = http.send(HttpRequest.newBuilder(URI.create(base + "/journal/download")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, download.statusCode());
            assertEquals(download.body(), java.nio.file.Files.readString(temp.resolve("journal.jsonl")));
            var unknownUser = http.send(HttpRequest.newBuilder(URI.create(base + "/commands"))
                    .POST(HttpRequest.BodyPublishers.ofString("""
                            {"type":"action","userId":"missing","objectId":"НС-704","actionId":"begin"}
                            """)).build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(404, unknownUser.statusCode());
            assertEquals("UNKNOWN_USER", WebServerFactory.jsonMapper().readTree(unknownUser.body())
                    .at("/command/reason").asText());
        }
    }
}
