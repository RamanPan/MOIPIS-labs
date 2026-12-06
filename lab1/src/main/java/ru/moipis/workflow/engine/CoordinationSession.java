package ru.moipis.workflow.engine;

import com.fasterxml.jackson.databind.JsonNode;
import ru.moipis.workflow.catalog.CatalogService;
import ru.moipis.workflow.catalog.model.UserDefinition;
import ru.moipis.workflow.condition.DefaultConditionEvaluator;
import ru.moipis.workflow.condition.model.ConditionContext;
import ru.moipis.workflow.condition.model.DnfCondition;
import ru.moipis.workflow.condition.model.PredicateDefinition;
import ru.moipis.workflow.engine.CoordinationJournal.Entry;
import ru.moipis.workflow.engine.CoordinationJournal.Kind;
import ru.moipis.workflow.engine.CoordinationJournal.Outcome;
import ru.moipis.workflow.engine.exception.WorkflowException;
import ru.moipis.workflow.template.model.EventEmission;
import ru.moipis.workflow.template.model.ProcessTemplate;
import ru.moipis.workflow.template.model.StateDefinition;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static ru.moipis.workflow.engine.CoordinationJournal.Kind.*;
import static ru.moipis.workflow.engine.CoordinationJournal.Outcome.*;

/**
 * Исполняет шаблоны задач 3-1-1 и 3-1-2 и хранит снимки процессов в памяти.
 * Синхронизированные точки входа последовательно обрабатывают команды одного сеанса.
 */
public final class CoordinationSession {
    /** Текущий этап объекта и последнее успешное пользовательское действие, если оно было. */
    public record ProcessSnapshot(String stateId, String lastActionId) {}
    /** Запись исходной команды и записи всех попыток доставки порождённых событий. */
    public record Result(Entry command, List<Entry> deliveries) {}
    public record Snapshot(Map<String, ProcessSnapshot> processes, List<Entry> journal) {}
    public record Command(String type, String userId, String objectId, String actionId,
                          String parameterId, JsonNode value, JsonNode metadata) {}

    public record ObjectView(String id, String classId, ProcessSnapshot process, StateDefinition state,
                             Map<String, List<String>> composition,
                             Map<String, JsonNode> values,
                             Map<String, ru.moipis.workflow.catalog.model.ParameterDefinition> parameters,
                             boolean canStart, List<ru.moipis.workflow.template.model.ActionDefinition> actions,
                             List<String> editableParameters) {}
    public record View(List<ObjectView> objects, List<Entry> journal) {}

    private record ProcessMessage(String id, String parentId, String event, String source, String recipient) {}
    private record Step(String id, Kind kind, String objectId, String userId, String action,
                        ProcessMessage message, JsonNode command, Command submitted) {
        Step(String id, Kind kind, String objectId, String userId, String action,
             ProcessMessage message, JsonNode command) {
            this(id, kind, objectId, userId, action, message, command, null);
        }
    }
    private record Transition(String target, List<EventEmission> emit) {}
    private record ConditionResult(boolean matches, List<String> failedPredicates) {}

    @FunctionalInterface
    private interface Aggregation {
        boolean matches(List<String> objects, java.util.function.Predicate<String> predicate);
    }

    private static final Map<String, Aggregation> AGGREGATIONS =
            Map.of("all", (objects, predicate) -> objects.stream().allMatch(predicate));

    private final Map<String, ConfiguredObject> objects;
    private final Map<String, UserDefinition> users;
    private final Map<String, ProcessTemplate> templates;
    private final Map<String, ProcessSnapshot> processes = new HashMap<>();
    private final Queue<ProcessMessage> queue = new ArrayDeque<>();
    private final DefaultConditionEvaluator evaluator;
    private final CoordinationJournal journal;
    private final CatalogService classes;
    private final Map<String, Map<String, JsonNode>> values = new HashMap<>();
    private final CompositionIndex composition;
    private final boolean detailedAudit;
    private IOException stopped;

    CoordinationSession(Map<String, ConfiguredObject> objects, List<UserDefinition> users,
                        CatalogService classes, Map<String, ProcessTemplate> templates, CoordinationJournal journal,
                        boolean allowAbsentParameters, CompositionIndex composition, boolean detailedAudit) {
        this.objects = Map.copyOf(objects);
        this.users = index(users, UserDefinition::id);
        this.templates = templates;
        this.evaluator = new DefaultConditionEvaluator(classes, allowAbsentParameters);
        this.journal = journal;
        this.classes = classes;
        this.composition = composition;
        this.detailedAudit = detailedAudit;
        objects.forEach((id, object) -> values.put(id, ParameterValues.copy(object.values())));
    }

    public synchronized View view(String userId) throws IOException {
        var user = userId == null ? null : users.get(userId);
        var views = objects.values().stream().sorted(java.util.Comparator.comparing(ConfiguredObject::id)).map(object -> {
            var template = templates.get(object.classId());
            var process = processes.get(object.id());
            var state = process == null ? null : state(template, process);
            var parameters = classes.getEffectiveParameters(object.classId());
            boolean canStart = user != null && process == null && template != null
                    && WorkflowAccessPolicy.hasRole(user, template.createRoles());
            var actions = new ArrayList<ru.moipis.workflow.template.model.ActionDefinition>();
            var editable = new ArrayList<String>();
            if (user != null && state != null && WorkflowAccessPolicy.canAct(user, state)) {
                var ids = template.transitions().stream().filter(t -> t.from().equals(state.id()) && allows(t, user))
                        .map(t -> t.action()).collect(Collectors.toSet());
                template.actions().stream().filter(a -> ids.contains(a.id())).forEach(actions::add);
                parameters.keySet().stream().filter(state.editParameters()::allows).sorted().forEach(editable::add);
            }
            return new ObjectView(object.id(), object.classId(), process, state, composition.links(object),
                    ParameterValues.copy(values.get(object.id())), parameters, canStart, List.copyOf(actions), List.copyOf(editable));
        }).toList();
        return new View(views, journal.entries());
    }

    public synchronized Result submit(Command command) throws IOException {
        ensureRunning();
        Kind kind = switch (command.type() == null ? "" : command.type()) {
            case "start" -> START;
            case "action" -> ACTION;
            case "update_parameter" -> UPDATE_PARAMETER;
            default -> null;
        };
        var step = new Step(id(), kind, command.objectId(), command.userId(), command.actionId(), null, null, command);
        if (kind == null || missing(command.userId()) || missing(command.objectId())
                || kind == ACTION && missing(command.actionId())
                || kind == UPDATE_PARAMETER && (missing(command.parameterId()) || command.value() == null)
                || command.metadata() != null && !command.metadata().isObject()) {
            var before = processes.get(command.objectId());
            return new Result(record(step, before, before, ERROR, "INVALID_COMMAND"), List.of());
        }
        return execute(step);
    }

    private static boolean missing(String value) {
        return value == null || value.isBlank();
    }

    public synchronized Optional<ProcessSnapshot> findProcess(String objectId) {
        return Optional.ofNullable(processes.get(objectId));
    }

    synchronized Map<String, ProcessSnapshot> processSnapshots() {
        return Map.copyOf(processes);
    }

    public synchronized Snapshot snapshot() throws IOException {
        return new Snapshot(processSnapshots(), journal.entries());
    }

    public synchronized String journalText() throws IOException {
        return journal.text();
    }

    /** Запускает процесс для готового объекта от имени указанного пользователя. */
    public synchronized Result start(String userId, String objectId) throws IOException {
        return execute(new Step(id(), START, objectId, userId, null, null, null));
    }

    /** Применяет действие пользователя к текущему состоянию процесса объекта. */
    public synchronized Result action(String userId, String objectId, String actionId) throws IOException {
        return execute(new Step(id(), ACTION, objectId, userId, actionId, null, null));
    }

    /**
     * Принимает разобранную команду 3-1-1 вместе с исходным JSON для журнала.
     * Если обязательных полей не хватает, пишет {@code INVALID_COMMAND}.
     */
    synchronized Entry submit(Kind kind, String userId, String objectId, String actionId, JsonNode command) throws IOException {
        var step = new Step(id(), kind, objectId, userId, actionId, null, command);
        if (kind == null || userId == null || objectId == null || kind == ACTION && actionId == null) {
            var before = processes.get(objectId);
            return record(step, before, before, ERROR, "INVALID_COMMAND");
        }
        return execute(step).command();
    }

    /**
     * Выполняет команду, затем обрабатывает очередь событий в порядке добавления.
     * Каждая доставка возвращает отдельную запись, включая отказы получателя.
     */
    private Result execute(Step step) throws IOException {
        ensureRunning();
        Entry command = process(step);
        var deliveries = new ArrayList<Entry>();
        ProcessMessage message;
        while ((message = queue.poll()) != null) {
            try {
                deliveries.add(process(new Step(message.id(), EVENT, message.recipient(), null, null, message, null)));
            } catch (IOException failure) {
                if (detailedAudit || step.submitted() != null) {
                    stopped = failure;
                    queue.clear();
                }
                throw failure;
            }
        }
        return new Result(command, List.copyOf(deliveries));
    }

    private void ensureRunning() throws IOException {
        if (stopped != null) throw new IOException("Session stopped after an event audit write failed", stopped);
    }

    private static StateDefinition state(ProcessTemplate template, ProcessSnapshot process) {
        return template.states().stream().filter(candidate -> candidate.id().equals(process.stateId()))
                .findFirst().orElseThrow();
    }

    /**
     * Проверяет и фиксирует один шаг: запуск, пользовательское действие или доставку.
     * При отказе записывает прежний снимок как состояние до и после шага.
     */
    private Entry process(Step step) throws IOException {
        ProcessSnapshot before = processes.get(step.objectId());
        var object = step.objectId() == null ? null : objects.get(step.objectId());
        ProcessSnapshot after;
        List<ProcessMessage> outgoing = List.of();
        try {
            require(object != null, "UNKNOWN_OBJECT");
            if (step.submitted() != null) user(step.userId());
            // Шаблон ищется по точному классу объекта. Иерархия классов используется для параметров.
            ProcessTemplate template = templates.get(object.classId());
            if (step.kind() == START) {
                require(before == null, "PROCESS_ALREADY_STARTED");
                var user = user(step.userId());
                require(template != null, "NO_EXACT_TEMPLATE");
                require(WorkflowAccessPolicy.hasRole(user, template.createRoles()), "ACCESS_DENIED");
                StateDefinition initial = exactlyOne(template.states().stream()
                        .filter(StateDefinition::initial).toList(), "INVALID_INITIAL_STATE", ERROR);
                after = new ProcessSnapshot(initial.id(), null);
            } else {
                require(before != null, "PROCESS_NOT_STARTED");
                var state = state(template, before);
                require(!state.terminal(), "FINAL_STATE");
                if (step.kind() == UPDATE_PARAMETER) return updateParameter(step, object, before, state);
                Transition transition = step.kind() == ACTION
                        ? selectAction(step, object, template, state) : selectEvent(step, object, template, state);
                outgoing = outgoing(step, object, transition.emit());
                // Переход по событию сохраняет последнее успешное пользовательское действие.
                after = new ProcessSnapshot(transition.target(),
                        step.kind() == ACTION ? step.action() : before.lastActionId());
            }
        } catch (StepFailure failure) {
            return record(step, before, before, failure.outcome, failure.getMessage(), failure.explanation);
        } catch (WorkflowException failure) {
            return record(step, before, before, REJECTED, failure.code().name());
        } catch (IllegalArgumentException failure) {
            return record(step, before, before, ERROR, "TEMPLATE_ERROR: " + failure.getMessage());
        }
        // Публикуем снимок и сообщения только после успешной записи результата.
        Entry entry = record(step, before, after, SUCCESS, null);
        processes.put(step.objectId(), after);
        queue.addAll(outgoing);
        return entry;
    }

    private Entry updateParameter(Step step, ConfiguredObject object, ProcessSnapshot process,
                                  StateDefinition state) throws IOException {
        WorkflowAccessPolicy.requireStateAccess(user(step.userId()), state);
        var parameters = classes.getEffectiveParameters(object.classId());
        var command = step.submitted();
        var parameterId = command.parameterId();
        var value = command.value().deepCopy();
        ParameterValues.validate(parameterId, value, parameters);
        require(state.editParameters().allows(parameterId), "PARAMETER_NOT_EDITABLE");
        var current = values.get(object.id());
        var change = new CoordinationJournal.ParameterChange(parameterId, current.get(parameterId), value);
        var entry = record(step, process, process, SUCCESS, null, null, change);
        current.put(parameterId, value);
        return entry;
    }

    private static boolean allows(ru.moipis.workflow.template.model.TransitionDefinition transition,
                                  UserDefinition user) {
        return transition.roles().isEmpty() || WorkflowAccessPolicy.hasRole(user, transition.roles());
    }

    /**
     * Проверяет роль и отбирает переходы по текущему состоянию и действию.
     * Из кандидатов должен остаться один переход с истинным условием.
     */
    private Transition selectAction(Step step, ConfiguredObject object, ProcessTemplate template,
                                    StateDefinition state) {
        var user = user(step.userId());
        WorkflowAccessPolicy.requireStateAccess(user, state);
        var candidates = template.transitions().stream()
                .filter(t -> t.from().equals(state.id()) && t.action().equals(step.action())).toList();
        require(!candidates.isEmpty(), "INVALID_ACTION");
        candidates = candidates.stream().filter(t -> allows(t, user)).toList();
        require(!candidates.isEmpty(), "ACCESS_DENIED");
        var rejectedConditions = new ArrayList<ConditionResult>();
        var matching = new ArrayList<ru.moipis.workflow.template.model.TransitionDefinition>();
        for (var candidate : candidates) {
            var result = evaluate(candidate.condition(), object, template);
            if (result.matches()) matching.add(candidate);
            else rejectedConditions.add(result);
        }
        if (matching.isEmpty() && !rejectedConditions.isEmpty()) {
            String explanation = rejectedConditions.stream()
                    .map(result -> String.join(". ", result.failedPredicates()))
                    .collect(Collectors.joining(". Другой переход. "));
            throw new StepFailure(REJECTED, "CONDITION_NOT_MET", explanation);
        }
        var transition = exactlyOne(matching.stream()
                .toList(), "CONDITION_NOT_MET", REJECTED);
        return new Transition(transition.to(), transition.emit());
    }

    /**
     * Ищет переход получателя по состоянию, имени события, связи с отправителем и условию.
     * Источник уже прошёл проверку пользовательской команды при отправке события.
     */
    private Transition selectEvent(Step step, ConfiguredObject object, ProcessTemplate template,
                                   StateDefinition state) {
        ProcessMessage event = step.message();
        var transition = exactlyOne(template.eventTransitions().stream()
                .filter(t -> t.from().equals(state.id()) && t.event().equals(event.event()))
                .filter(t -> composition.targets(object, t.sourceLink()).contains(event.source()))
                .filter(t -> matches(t.condition(), object, template))
                .toList(), "NO_APPLICABLE_EVENT_TRANSITION", REJECTED);
        return new Transition(transition.to(), transition.emit());
    }

    private boolean matches(DnfCondition condition, ConfiguredObject object, ProcessTemplate template) {
        return evaluate(condition, object, template).matches();
    }

    /**
     * Вычисляет ДНФ для перехода. Внутри группы действует И, между группами действует ИЛИ.
     * При отказе возвращает пояснения о ложных литералах каждой группы.
     */
    private ConditionResult evaluate(DnfCondition condition, ConfiguredObject object, ProcessTemplate template) {
        if (condition == null) {
            return new ConditionResult(true, List.of());
        }
        var predicates = index(template.predicates(), PredicateDefinition::id);
        var context = new ConditionContext(object.classId(), values.get(object.id()));
        var failed = new ArrayList<String>();
        for (int groupIndex = 0; groupIndex < condition.groups().size(); groupIndex++) {
            var group = condition.groups().get(groupIndex);
            var groupFailures = new ArrayList<String>();
            for (var literal : group) {
                var predicate = predicates.get(literal.predicateId());
                boolean value = predicate.relatedProcess() == null
                        ? evaluator.evaluatePredicate(predicate, context)
                        : relatedMatches(predicate, object);
                // Отрицание применяется к готовому результату предиката, включая агрегацию по связи.
                if (literal.negated()) value = !value;
                if (!value) groupFailures.add(describe(predicate, object, literal.negated()));
            }
            if (groupFailures.isEmpty()) return new ConditionResult(true, List.of());
            failed.add("Вариант " + (groupIndex + 1) + ": " + String.join(", ", groupFailures));
        }
        return new ConditionResult(false, failed);
    }

    /**
     * Проверяет состояние или последнее успешное действие всех процессов по указанной связи.
     * Пустая связь, незапущенный процесс или отсутствующее поле дают ложь.
     */
    private boolean relatedMatches(PredicateDefinition predicate, ConfiguredObject object) {
        var related = predicate.relatedProcess();
        List<String> linked = composition.targets(object, related.link());
        return !linked.isEmpty() && AGGREGATIONS.get(related.aggregate()).matches(linked, target -> {
            ProcessSnapshot process = processes.get(target);
            if (process == null) return false;
            if ("parameter".equals(related.field())) {
                String parameterId = related.parameterId();
                var current = values.get(target);
                if (!current.containsKey(parameterId)) return false;
                var local = new PredicateDefinition(predicate.id(), predicate.title(), parameterId,
                        predicate.operator(), predicate.value(), null, null);
                return evaluator.evaluatePredicate(local, new ConditionContext(objects.get(target).classId(), current));
            }
            String expected = predicate.value().textValue();
            String actual = "state".equals(related.field()) ? process.stateId() : process.lastActionId();
            return actual != null && (predicate.operator().equals("=") == actual.equals(expected));
        });
    }

    /** Формирует пояснение отказа. Для параметра показывает его значение и проверяемое правило. */
    private String describe(PredicateDefinition predicate, ConfiguredObject object, boolean negated) {
        String expectation = negated ? "должно быть ложным" : "должно быть истинным";
        if (predicate.relatedProcess() != null) return predicate.title() + " — " + expectation;
        if (predicate.classId() != null) return predicate.title() + " (класс " + predicate.classId() + ") — " + expectation;
        var definition = classes.getEffectiveParameters(object.classId()).get(predicate.parameterId());
        var actual = values.get(object.id()).get(predicate.parameterId());
        String value = actual == null || actual.isNull() ? "не задано" : actual.asText(actual.toString());
        String title = definition == null ? predicate.parameterId() : definition.title();
        String rule = predicate.operator().equals("in_range") && definition != null
                ? "диапазон " + (definition.min() == null ? "без нижней границы" : "от " + definition.min())
                    + " до " + (definition.max() == null ? "без верхней границы" : definition.max())
                : predicate.title();
        return title + " = " + value + ". Условие «" + rule + "» " + expectation;
    }

    /**
     * Готовит сообщение для каждого получателя из именованной связи.
     * Пустая связь отклоняет исходный шаг до записи успеха и изменения состояния.
     */
    private List<ProcessMessage> outgoing(Step step, ConfiguredObject object, List<EventEmission> emissions) {
        List<ProcessMessage> messages = new ArrayList<>();
        for (EventEmission emission : emissions) {
            List<String> targets = composition.targets(object, emission.recipientLink());
            require(!targets.isEmpty(), "EMPTY_RECIPIENT_LINK: " + emission.recipientLink());
            for (String target : targets) {
                messages.add(new ProcessMessage(id(), step.id(), emission.event(), object.id(), target));
            }
        }
        return messages;
    }

    private UserDefinition user(String id) {
        var user = id == null ? null : users.get(id);
        require(user != null, "UNKNOWN_USER");
        return user;
    }

    private Entry record(Step step, ProcessSnapshot before, ProcessSnapshot after, Outcome outcome, String reason)
            throws IOException {
        return record(step, before, after, outcome, reason, null);
    }

    /** Создаёт запись журнала. Для доставки указывает ID породившей операции в {@code parentId}. */
    private Entry record(Step step, ProcessSnapshot before, ProcessSnapshot after, Outcome outcome, String reason,
                         String explanation) throws IOException {
        return record(step, before, after, outcome, reason, explanation, null);
    }

    private Entry record(Step step, ProcessSnapshot before, ProcessSnapshot after, Outcome outcome, String reason,
                         String explanation, CoordinationJournal.ParameterChange change) throws IOException {
        var message = step.message();
        var author = step.userId() == null ? null : users.get(step.userId());
        var entry = new Entry(step.id(), Instant.now().toString(), step.kind(), step.objectId(), step.userId(),
                step.action(), message == null ? null : message.event(), message == null ? null : message.source(),
                message == null ? null : message.recipient(), message == null ? null : message.parentId(),
                before == null ? null : before.stateId(), after == null ? null : after.stateId(), outcome, reason,
                step.command(), explanation, step.submitted() == null ? null : step.submitted().metadata(),
                change, author != null && (detailedAudit || step.submitted() != null) ? author.roles() : null);
        journal.append(entry);
        return entry;
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    private static <T> Map<String, T> index(List<T> items, Function<T, String> key) {
        return items.stream().collect(Collectors.toUnmodifiableMap(key, Function.identity()));
    }

    private static void require(boolean rule, String reason) {
        if (!rule) {
            throw new StepFailure(REJECTED, reason);
        }
    }

    /**
     * Возвращает единственного кандидата. Пустой список даёт указанную причину отказа или ошибки,
     * а несколько кандидатов означают неоднозначность перехода.
     */
    private static <T> T exactlyOne(List<T> matches, String missing, Outcome missingOutcome) {
        if (matches.isEmpty()) {
            throw new StepFailure(missingOutcome, missing);
        }
        if (matches.size() > 1) {
            throw new StepFailure(ERROR, "AMBIGUOUS_TRANSITION");
        }
        return matches.getFirst();
    }

    private static final class StepFailure extends RuntimeException {
        private final Outcome outcome;
        private final String explanation;

        private StepFailure(Outcome outcome, String reason) {
            this(outcome, reason, null);
        }

        private StepFailure(Outcome outcome, String reason, String explanation) {
            super(reason);
            this.explanation = explanation;
            this.outcome = outcome;
        }
    }
}
