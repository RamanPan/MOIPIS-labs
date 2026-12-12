package ru.moipis.workflow.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import ru.moipis.workflow.engine.CoordinationSession;
import ru.moipis.workflow.engine.model.record.CoordinationCommand;
import ru.moipis.workflow.engine.model.record.JournalEntry;
import ru.moipis.workflow.engine.record.CoordinationScenario;
import ru.moipis.workflow.web.dto.record.ApiError;

import java.io.IOException;
import java.util.Map;

final class TorWebController {
    private final CoordinationScenario scenario;
    private final CoordinationSession session;
    private final com.fasterxml.jackson.databind.ObjectMapper mapper = WebServerFactory.jsonMapper();

    TorWebController(CoordinationScenario scenario, CoordinationSession session) {
        this.scenario = scenario;
        this.session = session;
    }

    void register(RoutesConfig routes) {
        routes.get("/", ctx -> ctx.redirect("/tor.html"));
        routes.get("/api/tor", this::view);
        routes.post("/api/tor/commands", this::submit);
        routes.get("/api/tor/journal/download", ctx -> ctx
                .header("Content-Disposition", "attachment; filename=journal.jsonl")
                .contentType("application/x-ndjson; charset=UTF-8").result(session.journalText()));
    }

    private void view(Context context) throws IOException {
        String userId = context.queryParam("userId");
        var catalog = scenario.catalog();
        if (userId != null && catalog.users().stream().noneMatch(user -> user.id().equals(userId))) {
            response(context, 404, "UNKNOWN_USER", "Пользователь не найден");
            return;
        }
        var view = session.view(userId);
        context.json(Map.of("objects", view.objects(), "journal", view.journal(), "users", catalog.users(),
                "roles", catalog.roles(), "classes", catalog.classes(), "metadataFields", scenario.metadataFields(),
                "actions", catalog.templates().stream().flatMap(template -> template.actions().stream()).distinct().toList()));
    }

    private void submit(Context context) throws IOException {
        CoordinationCommand command;
        try {
            JsonNode body = mapper.readTree(context.body());
            if (body == null || !body.isObject()) {
                response(context, 400, "INVALID_COMMAND", "Ожидается JSON-объект команды");
                return;
            }
            var parsed = mapper.treeToValue(body, CoordinationCommand.class);
            command = new CoordinationCommand(parsed.type(), parsed.userId(), parsed.objectId(), parsed.actionId(),
                    parsed.parameterId(), body.get("value"), body.get("metadata"));
        } catch (JsonProcessingException e) {
            response(context, 400, "INVALID_COMMAND", "Проверьте JSON и типы полей команды");
            return;
        }
        var result = session.submit(command);
        context.status(status(result.command())).json(result);
    }

    private static int status(JournalEntry entry) {
        if (entry.outcome() == ru.moipis.workflow.engine.CoordinationJournal.Outcome.SUCCESS) return 200;
        return switch (entry.reason()) {
            case "INVALID_COMMAND", "UNKNOWN_PARAMETER", "INVALID_PARAMETER_TYPE" -> 400;
            case "ACCESS_DENIED", "PARAMETER_NOT_EDITABLE" -> 403;
            case "UNKNOWN_USER", "UNKNOWN_OBJECT" -> 404;
            default -> entry.outcome() == ru.moipis.workflow.engine.CoordinationJournal.Outcome.ERROR ? 500 : 409;
        };
    }

    private static void response(Context context, int status, String code, String message) {
        context.status(status).json(new ApiError(code, message, Map.of()));
    }
}
