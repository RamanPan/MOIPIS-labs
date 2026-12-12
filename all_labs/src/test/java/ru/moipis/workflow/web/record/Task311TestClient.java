package ru.moipis.workflow.web.record;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Лабораторная 3-1-1. Тестовый HTTP-клиент для чтения заказов и отправки команд процесса Б.3. */
public record Task311TestClient(HttpClient client, int port) {
    private static final ObjectMapper JSON = new ObjectMapper();

    public HttpResponse<String> get(String path) throws Exception {
        return client.send(request(path).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    public JsonNode read(String path) throws Exception {
        var response = get(path);
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    public JsonNode access(String id, String user) throws Exception {
        return read("/objects/" + id + "/access?userId=" + user);
    }

    public JsonNode command(String type, String object, String user, String action, int expected) throws Exception {
        var command = JSON.createObjectNode().put("type", type).put("objectId", object).put("userId", user);
        if (action != null) command.put("actionId", action);
        return send(command.toString(), expected);
    }

    public JsonNode send(String body, int expected) throws Exception {
        var request = request("/commands").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path));
    }
}
