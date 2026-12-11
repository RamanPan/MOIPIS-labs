package ru.moipis.workflow.autotests;

import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.moipis.workflow.autotests.utils.TorServerProcess;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Тест-план лабораторной 3-2 (журнал ТОиР насосов и компрессоров). Сервер запускается отдельным процессом
 * ({@code mvn -Pweb-3-2 compile exec:java}), команды уходят в {@code POST /api/tor/commands}, результат
 * проверяется по HTTP-ответу, снимку {@code GET /api/tor} и JSONL-журналу на диске.
 *
 * <p>У сеанса фиксированный состав оборудования, поэтому каждый сценарий поднимает свой процесс: общий сервер
 * оставил бы насос в состоянии предыдущего теста.
 */
@Epic("ТОиР насосов и компрессоров (3-2)")
class TorBlackBoxTest {
    private static final String PUMP = "НС-704";
    private static final String PUMP_MOTOR = "ЭД-41";
    private static final String PUMP_BEARING = "ПУ-01";
    private static final String COMPRESSOR = "КМ-319";
    private static final String COMPRESSOR_MOTOR = "ЭД-55";
    private static final String COMPRESSOR_BEARING = "ПУ-08";
    private static final String OTHER_PUMP = "НС-812";
    private static final String MECHANIC = "morozov";
    private static final String ELECTRICIAN = "ilyin";
    private static final String REVIEWER = "egorov";

    private static final String PLANNED_ROW = "{"
            + "\"journalRow\":1,\"work\":\"ТО-1\",\"plannedDate\":\"2026-02-12\",\"actualDate\":\"2026-02-12\","
            + "\"defect\":\"Дефектов не выявлено\",\"temperatureSource\":\"Температура корпуса\"}";
    private static final String BEARING_FAULT_ROW = "{"
            + "\"journalRow\":4,\"work\":\"Внеплановый ремонт\",\"plannedDate\":\"2026-10-09\","
            + "\"actualDate\":\"2026-10-09\","
            + "\"defect\":\"Перегрев корпуса до 64 °C и вибрация ПУ-01 6,4 мм/с\","
            + "\"temperatureSource\":\"Температура корпуса\",\"resolvedDate\":\"2026-10-11\","
            + "\"resolution\":\"Замена подшипников ПУ-01 и центровка валов\"}";
    private static final String MOTOR_FAULT_ROW = "{"
            + "\"journalRow\":2,\"work\":\"Текущий ремонт\",\"plannedDate\":\"2026-04-18\","
            + "\"actualDate\":\"2026-04-19\","
            + "\"defect\":\"Падение сопротивления изоляции статора ЭД-55 до 2,1 МОм\","
            + "\"temperatureSource\":\"Температура ступени сжатия\",\"resolvedDate\":\"2026-04-21\","
            + "\"resolution\":\"Сушка и пропитка обмотки ЭД-55\"}";

    private static void prepareForAcceptance(TorServerProcess server, String aggregate, String motor, String bearing,
                                             String temperature, String insulation, String vibration) throws Exception {
        start(server, MECHANIC, aggregate, "operating");
        start(server, MECHANIC, motor, "ready");
        start(server, MECHANIC, bearing, "ready");
        assertCommand(run(server, action(MECHANIC, aggregate, "begin", null)),
                200, "ACTION", aggregate, "operating", "maintenance", "SUCCESS", null);
        run(server, measurement(MECHANIC, aggregate, "temperature", temperature, 1));
        run(server, measurement(MECHANIC, motor, "insulation", insulation, 1));
        run(server, measurement(MECHANIC, bearing, "vibration", vibration, 1));
        assertCommand(run(server, action(MECHANIC, motor, "test_motor", null)),
                200, "ACTION", motor, "review", "ready", "SUCCESS", null);
        assertCommand(run(server, action(MECHANIC, bearing, "test_bearing", null)),
                200, "ACTION", bearing, "review", "ready", "SUCCESS", null);
        assertCommand(run(server, action(MECHANIC, aggregate, "sign", null)),
                200, "ACTION", aggregate, "maintenance", "inspection", "SUCCESS", null);
    }

    private static void start(TorServerProcess server, String userId, String objectId, String initialState) throws Exception {
        assertCommand(run(server, startCommand(userId, objectId)),
                200, "START", objectId, null, initialState, "SUCCESS", null);
    }

    private static Step run(TorServerProcess server, String body) throws Exception {
        HttpResponse<String> response = server.send("POST", "/api/tor/commands", body);
        return new Step(response.statusCode(), server.json(response));
    }

    private static JsonNode view(TorServerProcess server, String userId) throws Exception {
        String path = userId == null ? "/api/tor" : "/api/tor?userId=" + userId;
        HttpResponse<String> response = server.send("GET", path, null);
        assertEquals(200, response.statusCode(), response.body());
        return server.json(response);
    }

    private static JsonNode object(JsonNode view, String id) {
        for (JsonNode object : view.path("objects")) {
            if (id.equals(object.path("id").asText())) return object;
        }
        throw new AssertionError("Object " + id + " is not in the snapshot: " + view);
    }

    private static void assertActions(JsonNode object, String... actionIds) {
        Set<String> actual = new HashSet<>();
        object.path("actions").forEach(action -> actual.add(action.path("id").asText()));
        assertEquals(Set.of(actionIds), actual, object.path("actions").toString());
    }

    private static void assertCommand(Step step, int status, String kind, String objectId, String before, String after,
                                      String outcome, String reason) {
        assertEquals(status, step.status(), step.body().toString());
        JsonNode entry = step.command();
        String message = entry.toString();
        if (kind == null) {
            assertTrue(entry.path("kind").isNull(), message);
        } else {
            assertEquals(kind, entry.path("kind").asText(), message);
        }
        assertText(objectId, entry.path("objectId"), message);
        assertText(before, entry.path("before"), message);
        assertText(after, entry.path("after"), message);
        assertEquals(outcome, entry.path("outcome").asText(), message);
        assertText(reason, entry.path("reason"), message);
    }

    private static void assertEvent(JsonNode entry, String objectId, String before, String after, String outcome,
                                    String reason, String eventName, String sourceId, String parentId) {
        String message = entry.toString();
        assertEquals("EVENT", entry.path("kind").asText(), message);
        assertEquals(objectId, entry.path("objectId").asText(), message);
        assertText(before, entry.path("before"), message);
        assertText(after, entry.path("after"), message);
        assertEquals(outcome, entry.path("outcome").asText(), message);
        assertText(reason, entry.path("reason"), message);
        assertEquals(eventName, entry.path("eventName").asText(), message);
        assertEquals(sourceId, entry.path("sourceId").asText(), message);
        assertEquals(objectId, entry.path("recipientId").asText(), message);
        assertTrue(entry.path("userId").isNull(), message);
        assertEquals(parentId, entry.path("parentId").asText(), message);
    }

    private static void assertMeasurement(Step step, String parameterId, String before, String after) {
        assertEquals(200, step.status(), step.body().toString());
        JsonNode change = step.command().path("parameterChange");
        assertEquals("UPDATE_PARAMETER", step.command().path("kind").asText(), step.command().toString());
        assertEquals("SUCCESS", step.command().path("outcome").asText());
        assertEquals(parameterId, change.path("parameterId").asText(), change.toString());
        assertDecimal(before, change.path("before"));
        assertDecimal(after, change.path("after"));
        assertTrue(step.deliveries().isEmpty());
    }

    private static void assertMetadata(JsonNode entry, int row, String work, String actualDate) {
        JsonNode metadata = entry.path("metadata");
        assertEquals(row, metadata.path("journalRow").asInt(), entry.toString());
        assertEquals(work, metadata.path("work").asText(), entry.toString());
        assertEquals(actualDate, metadata.path("actualDate").asText(), entry.toString());
    }

    private static void assertDecimal(String expected, JsonNode actual) {
        if (expected == null) {
            assertTrue(actual.isNull() || actual.isMissingNode(), String.valueOf(actual));
        } else {
            assertFalse(actual.isMissingNode() || actual.isNull(), String.valueOf(actual));
            assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(actual.asText())), actual.toString());
        }
    }

    private static void assertText(String expected, JsonNode actual, String message) {
        if (expected == null) {
            assertTrue(actual.isNull() || actual.isMissingNode(), message);
        } else {
            assertEquals(expected, actual.asText(), message);
        }
    }

    private static void assertJournalMatchesDownload(TorServerProcess server) throws Exception {
        HttpResponse<String> download = server.send("GET", "/api/tor/journal/download", null);
        assertEquals(200, download.statusCode());
        assertTrue(download.headers().firstValue("content-type").orElse("").contains("application/x-ndjson"),
                download.headers().toString());
        assertEquals(Files.readString(server.journalPath(), StandardCharsets.UTF_8), download.body());
    }

    private static void assertUniqueIds(List<JsonNode> journal) {
        Set<String> ids = new HashSet<>();
        for (JsonNode entry : journal) {
            assertFalse(entry.path("id").asText().isBlank(), entry.toString());
            assertFalse(entry.path("timestamp").asText().isBlank(), entry.toString());
            assertTrue(ids.add(entry.path("id").asText()), "Duplicate id in " + entry);
        }
    }

    private static void assertUnusedPumpWasNotTouched(TorServerProcess server) throws Exception {
        JsonNode pump = object(view(server, null), OTHER_PUMP);
        assertTrue(pump.path("process").isNull(), pump.toString());
    }

    private static String startCommand(String userId, String objectId) {
        return "{\"type\":\"start\",\"userId\":\"" + userId + "\",\"objectId\":\"" + objectId + "\"}";
    }

    private static String action(String userId, String objectId, String actionId, String metadata) {
        String extra = metadata == null ? "" : ",\"metadata\":" + metadata;
        return "{\"type\":\"action\",\"userId\":\"" + userId + "\",\"objectId\":\"" + objectId
                + "\",\"actionId\":\"" + actionId + "\"" + extra + "}";
    }

    private static String measurement(String userId, String objectId, String parameterId, String value, int row) {
        return "{\"type\":\"update_parameter\",\"userId\":\"" + userId + "\",\"objectId\":\"" + objectId
                + "\",\"parameterId\":\"" + parameterId + "\",\"value\":" + value
                + ",\"metadata\":{\"journalRow\":" + row + "}}";
    }

    /**
     * Тест-кейс: плановая строка журнала по насосу НС-704. Слесарь начинает ТО-1, узлы уходят в ревизию по
     * событию, замеры в допуске фиксируются в журнале, старший механик принимает агрегат обратно в эксплуатацию.
     * Повторное «начать ТОиР» показывает, что процесс циклический, а не завершённый.
     */
    @Test
    @Description
    @DisplayName("[Lab 3.2] Плановое ТО-1 насоса возвращает его в эксплуатацию, и цикл можно начать снова")
    @Feature("Lab 3.2")
    @Story("Плановый цикл")
    @Severity(SeverityLevel.CRITICAL)
    void plannedPumpMaintenanceReturnsToOperationAndCanBeStartedAgain() throws Exception {
        try (var server = TorServerProcess.start()) {
            JsonNode page = view(server, null);
            assertEquals(9, page.path("objects").size());
            JsonNode pump = object(page, PUMP);
            assertEquals("pump", pump.path("classId").asText());
            assertEquals(PUMP_MOTOR, pump.path("composition").path("motor").get(0).asText());
            assertEquals(PUMP_BEARING, pump.path("composition").path("bearing").get(0).asText());
            assertEquals("ООО «ГазТрансСервис», насосно-компрессорное отделение ГНС",
                    pump.path("values").path("facility").asText());
            assertDecimal("60", pump.path("parameters").path("temperature").path("max"));
            assertDecimal("5", object(page, PUMP_MOTOR).path("parameters").path("insulation").path("min"));
            assertDecimal("4.5", object(page, PUMP_BEARING).path("parameters").path("vibration").path("max"));

            start(server, MECHANIC, PUMP, "operating");
            start(server, MECHANIC, PUMP_MOTOR, "ready");
            start(server, MECHANIC, PUMP_BEARING, "ready");

            Step begin = run(server, action(MECHANIC, PUMP, "begin", PLANNED_ROW));
            assertCommand(begin, 200, "ACTION", PUMP, "operating", "maintenance", "SUCCESS", null);
            assertEquals("mechanic", begin.command().path("roles").get(0).asText());
            assertMetadata(begin.command(), 1, "ТО-1", "2026-02-12");
            assertEquals(2, begin.deliveries().size());
            assertEvent(begin.deliveries().get(0), PUMP_MOTOR, "ready", "review", "SUCCESS", null,
                    "review_started", PUMP, begin.command().path("id").asText());
            assertEvent(begin.deliveries().get(1), PUMP_BEARING, "ready", "review", "SUCCESS", null,
                    "review_started", PUMP, begin.command().path("id").asText());

            assertMeasurement(run(server, measurement(MECHANIC, PUMP, "temperature", "42", 1)),
                    "temperature", null, "42");
            assertMeasurement(run(server, measurement(MECHANIC, PUMP_BEARING, "vibration", "2.3", 1)),
                    "vibration", null, "2.3");
            assertMeasurement(run(server, measurement(MECHANIC, PUMP_MOTOR, "insulation", "28", 1)),
                    "insulation", null, "28");
            assertCommand(run(server, action(MECHANIC, PUMP_MOTOR, "test_motor", null)),
                    200, "ACTION", PUMP_MOTOR, "review", "ready", "SUCCESS", null);
            assertCommand(run(server, action(MECHANIC, PUMP_BEARING, "test_bearing", null)),
                    200, "ACTION", PUMP_BEARING, "review", "ready", "SUCCESS", null);
            assertCommand(run(server, action(MECHANIC, PUMP, "sign", PLANNED_ROW)),
                    200, "ACTION", PUMP, "maintenance", "inspection", "SUCCESS", null);

            JsonNode beforeAccept = view(server, REVIEWER);
            assertActions(object(beforeAccept, PUMP), "accept", "rework");
            assertTrue(object(view(server, MECHANIC), PUMP).path("actions").isEmpty(),
                    "A mechanic has no actions while the pump is waiting for the reviewer");

            Step accept = run(server, action(REVIEWER, PUMP, "accept", PLANNED_ROW));
            assertCommand(accept, 200, "ACTION", PUMP, "inspection", "operating", "SUCCESS", null);
            assertEquals("reviewer", accept.command().path("roles").get(0).asText());
            assertMetadata(accept.command(), 1, "ТО-1", "2026-02-12");
            assertTrue(accept.deliveries().isEmpty());

            JsonNode after = view(server, MECHANIC);
            assertEquals("operating", object(after, PUMP).path("process").path("stateId").asText());
            assertEquals("test_motor", object(after, PUMP_MOTOR).path("process").path("lastActionId").asText());
            assertEquals("test_bearing", object(after, PUMP_BEARING).path("process").path("lastActionId").asText());
            assertDecimal("42", object(after, PUMP).path("values").path("temperature"));
            assertDecimal("2.3", object(after, PUMP_BEARING).path("values").path("vibration"));

            Step again = run(server, action(MECHANIC, PUMP, "begin", PLANNED_ROW));
            assertCommand(again, 200, "ACTION", PUMP, "operating", "maintenance", "SUCCESS", null);
            assertEvent(again.deliveries().get(0), PUMP_MOTOR, "ready", "review", "SUCCESS", null,
                    "review_started", PUMP, again.command().path("id").asText());
            assertEquals("test_motor", object(view(server, MECHANIC), PUMP_MOTOR).path("process").path("lastActionId").asText(),
                    "An incoming event moves the node to review without erasing its last successful action");

            assertJournalMatchesDownload(server);
            assertUniqueIds(server.journal());
        }
    }

    /**
     * Тест-кейс: одна и та же температура 61 °C. Для насоса допуск корпуса 60 °C, и приёмка отклоняется.
     * Для компрессора допуск 80 °C, и та же температура проходит. Узлы обоих агрегатов при этом исправны,
     * так что отказ вызван именно подвидом оборудования, а не узлами.
     */
    @Test
    @Description
    @DisplayName("[Lab 3.2] Температура 61 °C отклоняет приёмку насоса и проходит для компрессора")
    @Feature("Lab 3.2")
    @Story("Допуски подвидов")
    @Severity(SeverityLevel.CRITICAL)
    void theSameTemperatureFailsForAPumpAndPassesForACompressor() throws Exception {
        try (var server = TorServerProcess.start()) {
            JsonNode catalog = view(server, null);
            assertDecimal("60", object(catalog, PUMP).path("parameters").path("temperature").path("max"));
            assertDecimal("80", object(catalog, COMPRESSOR).path("parameters").path("temperature").path("max"));

            prepareForAcceptance(server, PUMP, PUMP_MOTOR, PUMP_BEARING, "61", "28", "2.3");
            Step pump = run(server, action(REVIEWER, PUMP, "accept", null));
            assertCommand(pump, 409, "ACTION", PUMP, "inspection", "inspection", "REJECTED", "CONDITION_NOT_MET");
            assertTrue(pump.command().path("explanation").asText().contains("Температура"), pump.command().toString());
            assertTrue(pump.command().path("explanation").asText().contains("61"), pump.command().toString());
            assertTrue(pump.deliveries().isEmpty());
            assertEquals("inspection", object(view(server, REVIEWER), PUMP).path("process").path("stateId").asText());

            prepareForAcceptance(server, COMPRESSOR, COMPRESSOR_MOTOR, COMPRESSOR_BEARING, "61", "17", "3.4");
            Step compressor = run(server, action(REVIEWER, COMPRESSOR, "accept", null));
            assertCommand(compressor, 200, "ACTION", COMPRESSOR, "inspection", "operating", "SUCCESS", null);
            assertEquals("operating", object(view(server, MECHANIC), COMPRESSOR).path("process").path("stateId").asText());
        }
    }

    /**
     * Тест-кейс: внеплановый ремонт насоса НС-704 из-за подшипника ПУ-01. Сбой узла сам выводит агрегат из
     * эксплуатации. Вибрация 6,4 мм/с не проходит контроль, приёмка отклоняется, проверяющий возвращает работу.
     * После замены подшипников (2,1 мм/с) и снижения температуры до 44 °C агрегат снова принимают.
     */
    @Test
    @Description
    @DisplayName("[Lab 3.2] Сбой подшипника выводит насос из эксплуатации, пока вибрация не вернётся в допуск")
    @Feature("Lab 3.2")
    @Story("Дефект узла и возврат на доработку")
    @Severity(SeverityLevel.CRITICAL)
    void aBearingFaultPullsThePumpOutOfOperationUntilVibrationIsBackInRange() throws Exception {
        try (var server = TorServerProcess.start()) {
            start(server, MECHANIC, PUMP, "operating");
            start(server, MECHANIC, PUMP_MOTOR, "ready");
            start(server, MECHANIC, PUMP_BEARING, "ready");

            Step fault = run(server, action(MECHANIC, PUMP_BEARING, "fault_bearing", BEARING_FAULT_ROW));
            assertCommand(fault, 200, "ACTION", PUMP_BEARING, "ready", "fault", "SUCCESS", null);
            assertMetadata(fault.command(), 4, "Внеплановый ремонт", "2026-10-09");
            assertEquals(3, fault.deliveries().size());
            assertEvent(fault.deliveries().get(0), PUMP, "operating", "maintenance", "SUCCESS", null,
                    "node_fault", PUMP_BEARING, fault.command().path("id").asText());
            String faultEventId = fault.deliveries().get(0).path("id").asText();
            assertEvent(fault.deliveries().get(1), PUMP_MOTOR, "ready", "review", "SUCCESS", null,
                    "review_started", PUMP, faultEventId);
            assertEvent(fault.deliveries().get(2), PUMP_BEARING, "fault", "fault", "SUCCESS", null,
                    "review_started", PUMP, faultEventId);

            assertMeasurement(run(server, measurement(MECHANIC, PUMP, "temperature", "64", 4)),
                    "temperature", null, "64");
            assertMeasurement(run(server, measurement(MECHANIC, PUMP_BEARING, "vibration", "6.4", 4)),
                    "vibration", null, "6.4");
            run(server, measurement(MECHANIC, PUMP_MOTOR, "insulation", "24", 4));
            assertCommand(run(server, action(MECHANIC, PUMP_BEARING, "repair_bearing", BEARING_FAULT_ROW)),
                    200, "ACTION", PUMP_BEARING, "fault", "review", "SUCCESS", null);
            Step rejectedTest = run(server, action(MECHANIC, PUMP_BEARING, "test_bearing", null));
            assertCommand(rejectedTest, 409, "ACTION", PUMP_BEARING, "review", "review", "REJECTED", "CONDITION_NOT_MET");
            assertTrue(rejectedTest.deliveries().isEmpty());

            assertCommand(run(server, action(MECHANIC, PUMP, "sign", null)),
                    200, "ACTION", PUMP, "maintenance", "inspection", "SUCCESS", null);
            Step rejectedAccept = run(server, action(REVIEWER, PUMP, "accept", null));
            assertCommand(rejectedAccept, 409, "ACTION", PUMP, "inspection", "inspection", "REJECTED", "CONDITION_NOT_MET");

            Step rework = run(server, action(REVIEWER, PUMP, "rework", BEARING_FAULT_ROW));
            assertCommand(rework, 200, "ACTION", PUMP, "inspection", "maintenance", "SUCCESS", null);
            assertEquals("Перегрев корпуса до 64 °C и вибрация ПУ-01 6,4 мм/с",
                    rework.command().path("metadata").path("defect").asText());
            assertEvent(rework.deliveries().get(0), PUMP_MOTOR, "review", "review", "SUCCESS", null,
                    "review_started", PUMP, rework.command().path("id").asText());
            assertEvent(rework.deliveries().get(1), PUMP_BEARING, "review", "review", "SUCCESS", null,
                    "review_started", PUMP, rework.command().path("id").asText());

            assertMeasurement(run(server, measurement(MECHANIC, PUMP, "temperature", "44", 4)),
                    "temperature", "64", "44");
            assertMeasurement(run(server, measurement(MECHANIC, PUMP_BEARING, "vibration", "2.1", 4)),
                    "vibration", "6.4", "2.1");
            assertCommand(run(server, action(MECHANIC, PUMP_MOTOR, "test_motor", null)),
                    200, "ACTION", PUMP_MOTOR, "review", "ready", "SUCCESS", null);
            assertCommand(run(server, action(MECHANIC, PUMP_BEARING, "test_bearing", null)),
                    200, "ACTION", PUMP_BEARING, "review", "ready", "SUCCESS", null);
            run(server, action(MECHANIC, PUMP, "sign", BEARING_FAULT_ROW));
            Step accept = run(server, action(REVIEWER, PUMP, "accept", BEARING_FAULT_ROW));
            assertCommand(accept, 200, "ACTION", PUMP, "inspection", "operating", "SUCCESS", null);
            assertEquals("2026-10-11", accept.command().path("metadata").path("resolvedDate").asText());
            assertEquals("Замена подшипников ПУ-01 и центровка валов",
                    accept.command().path("metadata").path("resolution").asText());
            assertEquals("operating", object(view(server, MECHANIC), PUMP).path("process").path("stateId").asText());
            assertDecimal("2.1", object(view(server, MECHANIC), PUMP_BEARING).path("values").path("vibration"));
            assertJournalMatchesDownload(server);
        }
    }

    /**
     * Тест-кейс: текущий ремонт компрессора КМ-319. Изоляция двигателя 2,1 МОм ниже допуска 5 МОм, поэтому
     * проверка отклоняется. Электромонтёр сушит обмотку до 18,5 МОм. Температура 64 °C для компрессора допустима
     * (допуск 80 °C), и после ремонта старший механик принимает агрегат. Слесарь ведёт агрегат, электромонтёр —
     * только двигатель.
     */
    @Test
    @Description
    @DisplayName("[Lab 3.2] Электромонтёр устраняет низкую изоляцию, и компрессор принимают при 64 °C")
    @Feature("Lab 3.2")
    @Story("Дефект двигателя и роль электромонтёра")
    @Severity(SeverityLevel.CRITICAL)
    void anElectricianRestoresMotorInsulationBeforeTheCompressorIsAccepted() throws Exception {
        try (var server = TorServerProcess.start()) {
            start(server, MECHANIC, COMPRESSOR, "operating");
            start(server, MECHANIC, COMPRESSOR_MOTOR, "ready");
            start(server, MECHANIC, COMPRESSOR_BEARING, "ready");
            Step begin = run(server, action(MECHANIC, COMPRESSOR, "begin", MOTOR_FAULT_ROW));
            assertCommand(begin, 200, "ACTION", COMPRESSOR, "operating", "maintenance", "SUCCESS", null);

            Step foreignMeasurement = run(server, measurement(ELECTRICIAN, COMPRESSOR, "temperature", "64", 2));
            assertCommand(foreignMeasurement, 403, "UPDATE_PARAMETER", COMPRESSOR, "maintenance", "maintenance",
                    "REJECTED", "ACCESS_DENIED");

            assertMeasurement(run(server, measurement(ELECTRICIAN, COMPRESSOR_MOTOR, "insulation", "2.1", 2)),
                    "insulation", null, "2.1");
            Step fault = run(server, action(ELECTRICIAN, COMPRESSOR_MOTOR, "fault_motor", MOTOR_FAULT_ROW));
            assertCommand(fault, 200, "ACTION", COMPRESSOR_MOTOR, "review", "fault", "SUCCESS", null);
            assertEquals("electrician", fault.command().path("roles").get(0).asText());
            assertEquals(1, fault.deliveries().size());
            assertEvent(fault.deliveries().getFirst(), COMPRESSOR, "maintenance", "maintenance", "SUCCESS", null,
                    "node_fault", COMPRESSOR_MOTOR, fault.command().path("id").asText());

            assertCommand(run(server, action(ELECTRICIAN, COMPRESSOR_MOTOR, "repair_motor", MOTOR_FAULT_ROW)),
                    200, "ACTION", COMPRESSOR_MOTOR, "fault", "review", "SUCCESS", null);
            Step rejected = run(server, action(ELECTRICIAN, COMPRESSOR_MOTOR, "test_motor", null));
            assertCommand(rejected, 409, "ACTION", COMPRESSOR_MOTOR, "review", "review", "REJECTED", "CONDITION_NOT_MET");

            assertMeasurement(run(server, measurement(MECHANIC, COMPRESSOR, "temperature", "64", 2)),
                    "temperature", null, "64");
            run(server, measurement(MECHANIC, COMPRESSOR_BEARING, "vibration", "3.2", 2));
            assertMeasurement(run(server, measurement(ELECTRICIAN, COMPRESSOR_MOTOR, "insulation", "18.5", 2)),
                    "insulation", "2.1", "18.5");
            Step tested = run(server, action(ELECTRICIAN, COMPRESSOR_MOTOR, "test_motor", null));
            assertCommand(tested, 200, "ACTION", COMPRESSOR_MOTOR, "review", "ready", "SUCCESS", null);
            assertEquals("ilyin", tested.command().path("userId").asText());
            run(server, action(MECHANIC, COMPRESSOR_BEARING, "test_bearing", null));
            run(server, action(MECHANIC, COMPRESSOR, "sign", MOTOR_FAULT_ROW));
            Step accept = run(server, action(REVIEWER, COMPRESSOR, "accept", MOTOR_FAULT_ROW));
            assertCommand(accept, 200, "ACTION", COMPRESSOR, "inspection", "operating", "SUCCESS", null);
            assertEquals("2026-04-19", accept.command().path("metadata").path("actualDate").asText());
            assertEquals("Сушка и пропитка обмотки ЭД-55", accept.command().path("metadata").path("resolution").asText());

            assertTrue(server.journal().stream().anyMatch(entry ->
                    "repair_motor".equals(entry.path("actionId").asText())
                            && "ilyin".equals(entry.path("userId").asText())
                            && entry.path("metadata").path("journalRow").asInt() == 2));
            assertDecimal("64", object(view(server, MECHANIC), COMPRESSOR).path("values").path("temperature"));
            assertDecimal("18.5", object(view(server, MECHANIC), COMPRESSOR_MOTOR).path("values").path("insulation"));
        }
    }

    /**
     * Тест-кейс: отказы не двигают процесс и всё равно попадают в журнал. Чужая роль, повторный запуск,
     * неизвестные объект и пользователь, действие до запуска, замер в состоянии без редактирования, битый JSON.
     * Команда «начать ТОиР» при незапущенных узлах выполняется, а доставка каждому узлу отклоняется отдельно.
     * Слесарь не принимает агрегат: это действие старшего механика, и без исправных узлов оно тоже отклоняется.
     */
    @Test
    @Description
    @DisplayName("[Lab 3.2] Отказы не меняют состояние; незапущенный узел отклоняет доставку отдельно от команды")
    @Feature("Lab 3.2")
    @Story("Отказы команд и доставки")
    @Severity(SeverityLevel.CRITICAL)
    void refusalsStayInTheJournalAndAMissingNodeRejectsOnlyItsDelivery() throws Exception {
        try (var server = TorServerProcess.start()) {
            HttpResponse<String> emptyDownload = server.send("GET", "/api/tor/journal/download", null);
            assertEquals(200, emptyDownload.statusCode());
            assertEquals("", emptyDownload.body());

            HttpResponse<String> broken = server.send("POST", "/api/tor/commands", "{");
            assertEquals(400, broken.statusCode());
            assertEquals("INVALID_COMMAND", server.json(broken).path("code").asText());
            assertTrue(server.json(broken).path("command").isMissingNode());
            assertTrue(server.journal().isEmpty(), "A body that is not JSON must not be written to the journal");

            HttpResponse<String> unknownUserView = server.send("GET", "/api/tor?userId=missing", null);
            assertEquals(404, unknownUserView.statusCode());
            assertEquals("UNKNOWN_USER", server.json(unknownUserView).path("code").asText());

            assertCommand(run(server, "{}"), 400, null, null, null, null, "ERROR", "INVALID_COMMAND");
            assertCommand(run(server, action("missing", PUMP, "begin", null)),
                    404, "ACTION", PUMP, null, null, "REJECTED", "UNKNOWN_USER");
            assertCommand(run(server, startCommand(REVIEWER, PUMP)),
                    403, "START", PUMP, null, null, "REJECTED", "ACCESS_DENIED");
            assertCommand(run(server, startCommand(MECHANIC, PUMP)),
                    200, "START", PUMP, null, "operating", "SUCCESS", null);
            assertCommand(run(server, startCommand(MECHANIC, PUMP)),
                    409, "START", PUMP, "operating", "operating", "REJECTED", "PROCESS_ALREADY_STARTED");
            assertCommand(run(server, startCommand(MECHANIC, "НЕТ-ТАКОГО")),
                    404, "START", "НЕТ-ТАКОГО", null, null, "REJECTED", "UNKNOWN_OBJECT");
            assertCommand(run(server, action(MECHANIC, PUMP_MOTOR, "test_motor", null)),
                    409, "ACTION", PUMP_MOTOR, null, null, "REJECTED", "PROCESS_NOT_STARTED");
            assertCommand(run(server, measurement(MECHANIC, PUMP, "temperature", "42", 1)),
                    403, "UPDATE_PARAMETER", PUMP, "operating", "operating", "REJECTED", "PARAMETER_NOT_EDITABLE");
            assertCommand(run(server, action(REVIEWER, PUMP, "begin", null)),
                    403, "ACTION", PUMP, "operating", "operating", "REJECTED", "ACCESS_DENIED");
            assertEquals("operating", object(view(server, MECHANIC), PUMP).path("process").path("stateId").asText());

            Step begin = run(server, action(MECHANIC, PUMP, "begin", null));
            assertCommand(begin, 200, "ACTION", PUMP, "operating", "maintenance", "SUCCESS", null);
            assertEquals(2, begin.deliveries().size());
            assertEvent(begin.deliveries().get(0), PUMP_MOTOR, null, null, "REJECTED", "PROCESS_NOT_STARTED",
                    "review_started", PUMP, begin.command().path("id").asText());
            assertEvent(begin.deliveries().get(1), PUMP_BEARING, null, null, "REJECTED", "PROCESS_NOT_STARTED",
                    "review_started", PUMP, begin.command().path("id").asText());

            assertCommand(run(server, action(MECHANIC, PUMP, "sign", null)),
                    200, "ACTION", PUMP, "maintenance", "inspection", "SUCCESS", null);
            assertCommand(run(server, action(MECHANIC, PUMP, "accept", null)),
                    403, "ACTION", PUMP, "inspection", "inspection", "REJECTED", "ACCESS_DENIED");
            Step reviewer = run(server, action(REVIEWER, PUMP, "accept", null));
            assertCommand(reviewer, 409, "ACTION", PUMP, "inspection", "inspection", "REJECTED", "CONDITION_NOT_MET");
            assertEquals("inspection", object(view(server, REVIEWER), PUMP).path("process").path("stateId").asText());
            assertTrue(object(view(server, null), PUMP_MOTOR).path("process").isNull());

            assertEquals(15, server.journal().size());
            assertJournalMatchesDownload(server);
            assertTrue(server.journal().stream().anyMatch(entry -> "REJECTED".equals(entry.path("outcome").asText())));
            assertUnusedPumpWasNotTouched(server);
        }
    }

    private record Step(int status, JsonNode body) {
        private JsonNode command() {
            return body.path("command");
        }

        private List<JsonNode> deliveries() {
            List<JsonNode> deliveries = new ArrayList<>();
            body.path("deliveries").forEach(deliveries::add);
            return deliveries;
        }
    }
}
