package ru.moipis.workflow.template;

import ru.moipis.workflow.catalog.CatalogService;
import ru.moipis.workflow.catalog.model.record.ObjectClassDefinition;
import ru.moipis.workflow.catalog.model.record.RoleDefinition;
import ru.moipis.workflow.condition.model.record.ConditionLiteral;
import ru.moipis.workflow.condition.model.record.DnfCondition;
import ru.moipis.workflow.condition.model.record.PredicateDefinition;
import ru.moipis.workflow.repository.Repository;
import ru.moipis.workflow.repository.model.record.StoreData;
import ru.moipis.workflow.statemachine.factory.record.StateMachineConfiguration;
import ru.moipis.workflow.template.exception.NoTemplateForClassException;
import ru.moipis.workflow.template.model.record.ActionDefinition;
import ru.moipis.workflow.template.model.record.EventTransitionDefinition;
import ru.moipis.workflow.template.model.record.ProcessTemplate;
import ru.moipis.workflow.template.model.record.StateDefinition;
import ru.moipis.workflow.template.model.record.TransitionDefinition;
import ru.moipis.workflow.template.record.TemplateIndex;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class TemplateCatalogService {

    private final CatalogService classes;
    private final Repository repository;
    private final boolean allowAbsentPredicateParameters;

    public TemplateCatalogService(CatalogService classes, Repository repository) throws IOException {
        this(classes, repository, false);
    }

    public TemplateCatalogService(CatalogService classes, Repository repository,
                                  boolean allowAbsentPredicateParameters) throws IOException {
        this.classes = required(classes, "Class catalog");
        this.repository = required(repository, "Repository");
        this.allowAbsentPredicateParameters = allowAbsentPredicateParameters;
        loadTemplates();
    }

    public ProcessTemplate getTemplate(String templateId) throws IOException {
        return snapshot(findTemplate(loadTemplates(), templateId));
    }

    public ProcessTemplate resolveTemplate(String classId) throws IOException {
        return snapshot(resolveTemplate(loadTemplates(), classId));
    }

    public ProcessTemplate copyTemplate(String sourceId, String targetClassId, String newTemplateId) throws IOException {
        StoreData committed = repository.update(store -> prepareTemplateCopy(store, sourceId, targetClassId, newTemplateId));
        return snapshot(committed.templates().stream().filter(template -> template.id().equals(newTemplateId))
                .findFirst().orElseThrow());
    }

    private StoreData prepareTemplateCopy(StoreData store, String sourceId, String targetClassId, String newTemplateId) {
        TemplateIndex loaded = indexTemplates(store);
        ProcessTemplate source = findTemplate(loaded, sourceId);
        classes.getClass(targetClassId);
        requireId(newTemplateId, "Template");
        if (loaded.byId().containsKey(newTemplateId)) {
            throw new IllegalArgumentException("Duplicate template id: " + newTemplateId);
        }
        if (loaded.byClass().containsKey(targetClassId)) {
            throw new IllegalArgumentException("Class already has its own template: " + targetClassId);
        }
        ProcessTemplate copied = snapshot(new ProcessTemplate(newTemplateId, source.title(), targetClassId,
                source.createRoles(), source.actions(), source.predicates(), source.states(), source.transitions(),
                source.eventTransitions()));
        validateReferences(classes, copied, indexById(store.roles(), RoleDefinition::id, "Role").keySet(),
                allowAbsentPredicateParameters);
        List<ProcessTemplate> templates = new ArrayList<>(store.templates());
        templates.add(copied);
        return new StoreData(store.schemaVersion(), store.classes(), store.roles(), store.users(),
                List.copyOf(templates), store.objects(), store.history());
    }

    /** Возвращает шаблоны после проверки каталога и ссылок внутри шаблонов. */
    public List<ProcessTemplate> getTemplates() throws IOException {
        return snapshots(loadTemplates());
    }

    /** Validates and snapshots templates from an in-memory scenario. */
    public static List<ProcessTemplate> getTemplates(CatalogService classes, StoreData store,
                                                     boolean allowAbsentPredicateParameters) {
        return snapshots(indexTemplates(classes, store, allowAbsentPredicateParameters));
    }

    private static List<ProcessTemplate> snapshots(TemplateIndex templates) {
        return templates.byId().values().stream().map(TemplateCatalogService::snapshot).toList();
    }

    public StateMachineConfiguration prepareStateMachineConfiguration(String classId) throws IOException {
        ProcessTemplate template = resolveTemplate(classId);
        List<StateDefinition> initialStates = template.states().stream().filter(StateDefinition::initial).toList();
        if (initialStates.size() != 1) {
            throw new IllegalArgumentException("Template must have exactly one initial state: " + template.id());
        }
        return new StateMachineConfiguration(classId, initialStates.getFirst().id(), template,
                classes.getEffectiveParameters(classId));
    }

    private TemplateIndex loadTemplates() throws IOException {
        return indexTemplates(required(repository.load(), "Store"));
    }

    private TemplateIndex indexTemplates(StoreData store) {
        return indexTemplates(classes, store, allowAbsentPredicateParameters);
    }

    private static TemplateIndex indexTemplates(CatalogService classes, StoreData store,
                                            boolean allowAbsentPredicateParameters) {
        Map<String, ProcessTemplate> byId = indexById(store.templates(), ProcessTemplate::id, "Template");
        Set<String> roleIds = indexById(store.roles(), RoleDefinition::id, "Role").keySet();
        Map<String, ProcessTemplate> byClass = new LinkedHashMap<>();
        for (ProcessTemplate template : byId.values()) {
            if (byClass.putIfAbsent(template.classId(), template) != null) {
                throw new IllegalArgumentException("Multiple own templates for class: " + template.classId());
            }
            validateReferences(classes, template, roleIds, allowAbsentPredicateParameters);
        }
        return new TemplateIndex(byId, byClass);
    }

    private static ProcessTemplate findTemplate(TemplateIndex templates, String templateId) {
        ProcessTemplate template = templates.byId().get(templateId);
        if (template == null) {
            throw new IllegalArgumentException("Unknown template: " + templateId);
        }
        return template;
    }

    private ProcessTemplate resolveTemplate(TemplateIndex templates, String classId) {
        classes.getClass(classId);
        ProcessTemplate template = findForClass(classes, templates.byClass(), classId);
        if (template == null) {
            throw new NoTemplateForClassException(classId);
        }
        return template;
    }

    private static ProcessTemplate findForClass(CatalogService classes, Map<String, ProcessTemplate> byClass,
                                                String classId) {
        ProcessTemplate own = byClass.get(classId);
        if (own != null) {
            return own;
        }
        for (ObjectClassDefinition ancestor : classes.getAncestors(classId)) {
            ProcessTemplate inherited = byClass.get(ancestor.id());
            if (inherited != null) {
                return inherited;
            }
        }
        return null;
    }

    public Map<String, ProcessTemplate> templatesByClass(List<ProcessTemplate> templates,
                                                        List<String> classIds, boolean inherit) {
        return templatesByClass(classes, templates, classIds, inherit);
    }

    public static Map<String, ProcessTemplate> templatesByClass(CatalogService classes, List<ProcessTemplate> templates,
                                                               List<String> classIds, boolean inherit) {
        Map<String, ProcessTemplate> own = new java.util.HashMap<>();
        templates.forEach(template -> own.put(template.classId(), template));
        if (!inherit) return Map.copyOf(own);
        Map<String, ProcessTemplate> effective = new java.util.HashMap<>(own);
        for (String id : classIds) {
            ProcessTemplate template = findForClass(classes, own, id);
            if (template != null) effective.put(id, template);
        }
        return Map.copyOf(effective);
    }

    private static void validateReferences(CatalogService classes, ProcessTemplate template, Set<String> roleIds,
                                           boolean allowAbsentPredicateParameters) {
        Set<String> parameterIds = classes.getEffectiveParameters(template.classId()).keySet();
        Set<String> actionIds = indexById(template.actions(), ActionDefinition::id, "Action").keySet();
        Map<String, PredicateDefinition> predicates = indexById(template.predicates(), PredicateDefinition::id, "Predicate");
        Map<String, StateDefinition> states = indexById(template.states(), StateDefinition::id, "State");
        requireReferences(template.createRoles(), roleIds, "create roles of template " + template.id());
        for (PredicateDefinition predicate : predicates.values()) {
            if (predicate.relatedProcess() != null) {
                boolean parameter = "parameter".equals(predicate.relatedProcess().field());
                if (predicate.classId() != null || predicate.parameterId() != null || (parameter
                        ? !Set.of("filled", "in_range", "=", "!=", "<", "<=", ">", ">=").contains(predicate.operator())
                        : (!("=".equals(predicate.operator()) || "!=".equals(predicate.operator()))
                        || predicate.value() == null || !predicate.value().isTextual()
                        || predicate.value().textValue().isBlank()))) {
                    throw new IllegalArgumentException("Invalid related process predicate: " + predicate.id());
                }
            } else if (predicate.classId() != null) {
                if (predicate.parameterId() != null) {
                    throw new IllegalArgumentException("Predicate cannot reference both a class and a parameter: " + predicate.id());
                }
                classes.getClass(predicate.classId());
            } else if (!allowAbsentPredicateParameters || predicate.parameterId() == null
                    || predicate.parameterId().isBlank()) {
                requireReference(predicate.parameterId(), parameterIds, "parameter of predicate " + predicate.id());
            }
        }
        for (StateDefinition state : states.values()) {
            requireReferences(state.roles(), roleIds, "roles of state " + state.id());
            requireReferences(state.editParameters().parameterIds(), parameterIds, "edit parameters of state " + state.id());
        }
        for (TransitionDefinition transition : required(template.transitions(), "Transitions")) {
            required(transition, "Transition");
            requireReference(transition.from(), states.keySet(), "source state in template " + template.id());
            requireReference(transition.to(), states.keySet(), "target state in template " + template.id());
            requireReference(transition.action(), actionIds, "action in template " + template.id());
            requireReferences(transition.roles(), roleIds, "roles of transition " + transition.action());
            validateCondition(transition.condition(), predicates.keySet(), template.id());
        }
        for (EventTransitionDefinition transition : template.eventTransitions()) {
            requireReference(transition.from(), states.keySet(), "event source state in " + template.id());
            requireReference(transition.to(), states.keySet(), "event target state in " + template.id());
            validateCondition(transition.condition(), predicates.keySet(), template.id());
        }
    }

    /** Проверяет, что каждый литерал ДНФ ссылается на объявленный предикат шаблона. */
    private static void validateCondition(DnfCondition condition, Set<String> predicates, String templateId) {
        if (condition == null) {
            return;
        }
        for (List<ConditionLiteral> group : required(condition.groups(), "Condition groups")) {
            for (ConditionLiteral literal : required(group, "Condition group")) {
                requireReference(required(literal, "Condition literal").predicateId(), predicates,
                        "predicate in template " + templateId);
            }
        }
    }

    private static <Element> Map<String, Element> indexById(
            Collection<Element> elements, Function<Element, String> identifier, String kind) {
        Map<String, Element> indexed = new LinkedHashMap<>();
        for (Element element : required(elements, kind + " definitions")) {
            String id = identifier.apply(required(element, kind));
            requireId(id, kind);
            if (indexed.putIfAbsent(id, element) != null) {
                throw new IllegalArgumentException("Duplicate " + kind + " id: " + id);
            }
        }
        return indexed;
    }

    private static void requireId(String id, String kind) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException(kind + " must have a non-blank id");
        }
    }

    private static <Value> Value required(Value value, String description) {
        if (value == null) {
            throw new IllegalArgumentException(description + " must not be null");
        }
        return value;
    }

    private static void requireReference(String id, Set<String> knownIds, String context) {
        if (id == null || !knownIds.contains(id)) {
            throw new IllegalArgumentException("Unknown reference '%s': %s".formatted(id, context));
        }
    }

    private static void requireReferences(Set<String> references, Set<String> knownIds, String context) {
        for (String reference : required(references, context)) {
            requireReference(reference, knownIds, context);
        }
    }

    private static ProcessTemplate snapshot(ProcessTemplate template) {
        return new ProcessTemplate(template.id(), template.title(), template.classId(), copySet(template.createRoles()),
                template.actions().stream().map(action -> new ActionDefinition(action.id(), action.title())).toList(),
                template.predicates().stream().map(predicate -> new PredicateDefinition(predicate.id(), predicate.title(),
                        predicate.parameterId(), predicate.operator(),
                        predicate.value() == null ? null : predicate.value().deepCopy(), predicate.classId(),
                        predicate.relatedProcess())).toList(),
                template.states().stream().map(state -> new StateDefinition(state.id(), state.title(), state.initial(),
                        state.terminal(), copySet(state.roles()), state.editParameters())).toList(),
                template.transitions().stream().map(transition -> new TransitionDefinition(transition.from(),
                        transition.action(), transition.to(), copyCondition(transition.condition()),
                        transition.emit(), transition.roles())).toList(),
                template.eventTransitions().stream().map(transition -> new EventTransitionDefinition(transition.from(),
                        transition.event(), transition.sourceLink(), transition.to(), copyCondition(transition.condition()),
                        transition.emit())).toList());
    }

    private static Set<String> copySet(Set<String> values) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }

    private static DnfCondition copyCondition(DnfCondition condition) {
        if (condition == null) {
            return null;
        }
        return new DnfCondition(condition.groups().stream().map(group -> group.stream()
                .map(literal -> new ConditionLiteral(literal.predicateId(), literal.negated())).toList()).toList());
    }
}
