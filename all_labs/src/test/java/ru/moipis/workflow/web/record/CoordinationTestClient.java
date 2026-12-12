package ru.moipis.workflow.web.record;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Лабораторная 3-1-2. Тестовый HTTP-клиент для проверки координации заказа и заказчика. */
public record CoordinationTestClient(HttpClient client, int port) {
    private static final ObjectMapper JSON = new ObjectMapper();

    public JsonNode state() throws Exception {
        var response = get("/api/coordination");
        assertEquals(200, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    public HttpResponse<String> get(String path) throws Exception {
        return client.send(request(path).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    public JsonNode command(String type, String user, String object, String action, int status) throws Exception {
        var body = JSON.createObjectNode().put("type", type).put("userId", user).put("objectId", object);
        if (action != null) body.put("actionId", action);
        var request = request("/api/coordination/commands").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), response.body());
        return JSON.readTree(response.body());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }
}
