# Разбор ядра приложения для защиты 3-1-1 и 3-1-2

Обе работы исполняет `CoordinationSession`. В 3-1-1 он запускает процесс над готовым объектом и проверяет пользовательские переходы. В 3-1-2 тот же исполнитель читает снимки связанных процессов и доставляет внутренние события. Для защиты ориентируйтесь на профили `task-3-1-1`, `web-3-1-1`, `coordination` и `web-3-1-2`. Консоль и браузер служат точками входа. Сохранившийся профиль `web` первой редакции использует другое ядро и постоянное файловое хранилище. [Профили Maven](../../../pom.xml#L95).

## 3-1-1. Как исполняется процесс над одним объектом

### 1. CoordinationScenario — загрузка и сборка сеанса

**Файл и методы.** `CoordinationScenario.task311()` читает встроенный seed; `openTask311(Path)` готовит сеанс и возвращает `Task311Commands`. Приватный `open` создаёт `CatalogService`, загружает шаблоны через `TemplateCatalogService` и индексирует готовые объекты по ID. `TemplateCatalogService` проверяет ссылки внутри шаблона, например существование состояния и действия, указанных в переходе. В режиме 3-1-1 при загрузке дополнительно проверяется, что конфигурация не использует связанные предикаты, событийные переходы и отправку событий. [CoordinationScenario.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java#L43), [TemplateCatalogService.java](../../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java#L181), [seed Б.3](../../../src/main/resources/seed/task-3-1-1.json).

Три структуры разделяют данные заказа, общие правила и состояние отдельного запуска.

| Тип | Что хранит | По какому ключу сеанс его находит |
| --- | --- | --- |
| [`ConfiguredObject`](../../../src/main/java/ru/moipis/workflow/engine/ConfiguredObject.java#L10) | ID объекта, ID класса, значения параметров и именованные связи | ID объекта |
| [`ProcessTemplate`](../../../src/main/java/ru/moipis/workflow/template/model/ProcessTemplate.java#L8) | ID класса, роли запуска, действия, состояния, переходы и предикаты | ID класса |
| [`CoordinationSession.ProcessSnapshot`](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L43) | `stateId` и `lastActionId` конкретного процесса | ID объекта |

Два офисных заказа используют общий `ProcessTemplate`, а их снимки меняются независимо. При открытии сеанса карта снимков пуста. Готовый объект существует ещё до команды `start`.

### 2. CatalogService и ParameterValues — определения и значения

**Файл и метод.** `CatalogService.getEffectiveParameters` проходит родословную от корня к потомку. Определение с тем же ID заменяется целиком, а совместимость типа проверяется до замены. [CatalogService.java](../../../src/main/java/ru/moipis/workflow/catalog/CatalogService.java#L52).

```java
for (ObjectClassDefinition definition : getLineage(classId).reversed()) {
    for (ParameterDefinition parameter : definition.parameters()) {
        ParameterDefinition inherited = effective.get(parameter.id());
```

Например, `order` задаёт `quantity` с пределом 10 000, а `office_order` сужает предел до 500. `CoordinationScenario.open` для 3-1-1 подставляет эффективный `default`, если ключ пропущен. У Б3-002 срок поставки получает значение 14, а явно заданное `null` сохраняется. `ParameterValues.validate` проверяет наличие определения и тип значения. Число 700 у Б3-003 проходит эту проверку как целое. Его диапазон будет проверен при согласовании. [Переопределение quantity в seed](../../../src/main/resources/seed/task-3-1-1.json#L69), [подстановка default](../../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java#L92), [ParameterValues.java](../../../src/main/java/ru/moipis/workflow/engine/ParameterValues.java#L28).

### 3. Task311Commands и CoordinationSession — вход и запуск

**Файл и метод.** `Task311Commands.submit(String)` разбирает JSON, выделяет тип, пользователя, объект и действие. Некорректный JSON сохраняется как текст, чтобы его тоже можно было зафиксировать. При недопустимом типе или отсутствии обязательных полей `CoordinationSession.submit` записывает `ERROR / INVALID_COMMAND`. Бизнес-правила перехода применяет сам сеанс. [Task311Commands.java](../../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java#L56), [CoordinationSession.submit](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L130).

**Файл и метод.** В `CoordinationSession.planStep` запуск выбирает шаблон по точному классу объекта, проверяет повторный запуск и роли, затем находит единственное начальное состояние. [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L260).

```java
ProcessTemplate template = templates.get(object.classId());
if (step.kind() == START) {
    require(before == null, "PROCESS_ALREADY_STARTED");
    var user = user(step.userId());
    require(template != null, "NO_EXACT_TEMPLATE");
    require(WorkflowAccessPolicy.hasRole(user, template.createRoles()), "ACCESS_DENIED");
    StateDefinition initial = exactlyOne(template.states().stream()
            .filter(StateDefinition::initial).toList(), "INVALID_INITIAL_STATE", ERROR);
    after = new ProcessSnapshot(initial.id(), null);
```

ID шаблона Б.3 — `standard_order_supply`, владелец по полю `classId` — `office_order`. Наследование параметров и подбор шаблона — два разных механизма. `WorkflowAccessPolicy.hasRole` проверяет пересечение ролей пользователя и требуемых ролей. При запуске используются `createRoles` шаблона, при действии — роли текущего состояния. [Владелец шаблона в seed](../../../src/main/resources/seed/task-3-1-1.json#L174), [WorkflowAccessPolicy.java](../../../src/main/java/ru/moipis/workflow/engine/WorkflowAccessPolicy.java#L19).

### 4. CoordinationSession.selectAction и DefaultConditionEvaluator — правила перехода

**Файл и метод.** `selectAction` сначала проверяет роль на текущем этапе. Кандидаты должны совпасть с текущим состоянием и ID действия. Поэтому одинаковая команда `approve` на согласовании состава и на согласовании оплаты выбирает разные переходы. [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L308).

```java
WorkflowAccessPolicy.requireStateAccess(user(step.userId()), state);
var candidates = template.transitions().stream()
        .filter(t -> t.from().equals(state.id()) && t.action().equals(step.action())).toList();
require(!candidates.isEmpty(), "INVALID_ACTION");
```

`CoordinationSession.evaluate` перебирает группы `DnfCondition`. Внутри группы нужны все литералы, между группами достаточно одной истинной. Каждый литерал ссылается на предикат по ID, а `negated` инвертирует вычисленный результат. При ложной группе сеанс собирает пояснения через `describe`. `DefaultConditionEvaluator.evaluatePredicate` проверяет один локальный предикат и получает определения параметров фактического класса объекта. [Обход ДНФ](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L360), [пояснения отказа](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L400), [DefaultConditionEvaluator.java](../../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java#L94).

```java
if (operator.equals("in_range")) {
    BigDecimal numeric = definition.type().equals("integer")
            ? new BigDecimal(integer(actual)) : decimal(actual);
    return (definition.min() == null || numeric.compareTo(definition.min()) >= 0)
            && (definition.max() == null || numeric.compareTo(definition.max()) <= 0);
}
```

- **Б3-003.** Для `quantity=700` берётся максимальное значение 500. Предикат ложен, и `selectAction` выбрасывает `StepFailure` с причиной `CONDITION_NOT_MET`. Метод `process` перехватывает исключение и записывает отказ. Заказ остаётся на этапе `composition_approval`.
- **Б3-002.** При предоплате 40% обычная группа оплаты с пределом 30% ложна. При выполнении остальных требований офисная группа с пределом 50% истинна.
- **Неоднозначность.** Две истинные группы внутри одной ДНФ подтверждают одного кандидата. `AMBIGUOUS_TRANSITION` возникает, когда подходят два разных перехода. [ДНФ оплаты](../../../src/main/resources/seed/task-3-1-1.json#L504), [CoordinationSession.exactlyOne](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L475).

### 5. CoordinationJournal — результат и порядок фиксации

**Файл и методы.** `CoordinationSession.record` формирует `CoordinationJournal.Entry`. `append` дописывает одну UTF-8 строку JSONL. Если запись прервалась, код пытается восстановить прежнюю длину файла. У отказа и ошибки сеанс записывает прежний снимок и как `before`, и как `after`. У успеха новый снимок публикуется после успешной записи. [Формирование записи](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L443), [CoordinationJournal.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationJournal.java#L42).

```java
Entry entry = record(step, before, after, SUCCESS, null);
processes.put(step.objectId(), after);
queue.addAll(outgoing);
return entry;
```

В 3-1-1 `outgoing` пуст. Рабочие снимки находятся в JVM. Журнал сохраняется на диске для просмотра и выгрузки. После нового запуска снимки создаются снова командами `start`.

**Что открыть на защите.** Для одного сквозного просмотра начните с `Task311Commands.submit`, затем покажите ветку `START` и `selectAction`, предел количества в `DefaultConditionEvaluator` и строку `record` перед `processes.put`. Проверки удобно показать на методах `processesTheRouteAndLogsAllOutcomes` и `doesNotInheritATemplateOrApplyAnUnloggedStateChange`. [Task311CommandsTest.java](../../../src/test/java/ru/moipis/workflow/engine/Task311CommandsTest.java#L21), [JSONL прогона Б.3](../../evidence-3-1-1/journal.jsonl).

## 3-1-2. Как взаимодействуют процессы заказа и заказчика

### 1. ConfiguredObject, RelatedProcess и снимок связанного процесса

**Файлы и методы.** `CoordinationScenario.demo()` читает другой seed, а `open(Path)` открывает сеанс с поддержкой связанных предикатов и событий. `ConfiguredObject.linkedObjects` возвращает список ID по имени связи или пустой список. В конфигурации `order-1.customer` указывает на `company-1`, а `company-1.orders` — на `order-1`. Направления независимы и заданы явно. При загрузке сценарий проверяет, что все ID в связях существуют среди готовых объектов. [CoordinationScenario.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java#L39), [ConfiguredObject.java](../../../src/main/java/ru/moipis/workflow/engine/ConfiguredObject.java#L21), [связи в seed](../../../src/main/resources/seed/coordination-3-1-2.json#L260).

`RelatedProcess` задаёт имя связи, поле `state` или `last_action` и агрегатор. `CoordinationSession.relatedMatches` берёт снимок каждого объекта из карты `processes`. Имя стратегии выбирается из конфигурации. В реестре зарегистрирован `all`. [RelatedProcess.java](../../../src/main/java/ru/moipis/workflow/condition/model/RelatedProcess.java#L3), [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L379).

```java
return !linked.isEmpty() && AGGREGATIONS.get(related.aggregate()).matches(linked, target -> {
    ProcessSnapshot process = processes.get(target);
    if (process == null) return false;
    String actual = "state".equals(related.field()) ? process.stateId() : process.lastActionId();
    return actual != null && (predicate.operator().equals("=") == actual.equals(expected));
});
```

Пустая связь даёт ложь до вызова `all`. Если снимка нет или проверяемое поле отсутствует, сравнение ложно даже для `!=`. Отрицание в ДНФ применяется после вычисления результата предиката. В демонстрации `submit` и `confirm` требуют совместного выполнения трёх проверок: сумма входит в диапазон, заказчик в `verified`, его последнее успешное действие равно `approve`. Первый `submit` отклоняется, а после `approve` менеджер повторяет команду. [Предикаты и ДНФ заказа](../../../src/main/resources/seed/coordination-3-1-2.json#L78).

### 2. EventEmission и EventTransitionDefinition — две стороны сообщения

| Модель | На чьей стороне | Как используется в примере |
| --- | --- | --- |
| [`EventEmission`](../../../src/main/java/ru/moipis/workflow/template/model/EventEmission.java) | Источник | Переход `revise` задаёт имя `customer_changed` и `recipientLink=orders`. |
| [`EventTransitionDefinition`](../../../src/main/java/ru/moipis/workflow/template/model/EventTransitionDefinition.java) | Получатель | Заказ в `ready` принимает `customer_changed` с `sourceLink=customer` и переходит в `preparing`. При наличии условия оно вычисляется на объекте получателя. |
| [`CoordinationSession.ProcessMessage`](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L58) | Очередь сеанса | Несёт ID сообщения, ID породившего шага, имя события, ID источника и получателя. |

**Файл и метод.** `CoordinationSession.outgoing` готовит отдельное сообщение на каждого адресата. Если нужная связь отсутствует или пуста, `require` отклоняет исходный шаг до публикации снимка. Созданные сообщения попадают в очередь только после успешной записи и обновления источника. [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L419).

```java
List<String> targets = object.linkedObjects(emission.recipientLink());
require(!targets.isEmpty(), "EMPTY_RECIPIENT_LINK: " + emission.recipientLink());
for (String target : targets) {
    messages.add(new ProcessMessage(id(), step.id(), emission.event(), object.id(), target));
}
```

**Файл и метод.** `CoordinationSession.selectEvent` выбирает единственный событийный переход по состоянию, имени события, допустимому источнику и условию. Пользовательская роль здесь заменена проверкой правила приёма. [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L339).

```java
var transition = exactlyOne(template.eventTransitions().stream()
        .filter(t -> t.from().equals(state.id()) && t.event().equals(event.event()))
        .filter(t -> object.linkedObjects(t.sourceLink()).contains(event.source()))
        .filter(t -> matches(t.condition(), object, template))
        .toList(), "NO_APPLICABLE_EVENT_TRANSITION", REJECTED);
```

Повторная проверка отличается от прежнего согласования. У компании `lastActionId` становится `revise` после успешного пользовательского действия. У заказа событийный шаг меняет `stateId` на `preparing` и сохраняет прежний `lastActionId=submit`. Это различие видно в выражении, формирующем новый снимок. [CoordinationSession.planStep](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L278).

```java
after = new ProcessSnapshot(transition.target(),
        step.kind() == ACTION ? step.action() : before.lastActionId());
```

### 3. CoordinationSession.execute — порядок доставки и границы отказа

**Файл и метод.** `start` и `action` — синхронизированные точки входа. `execute` обрабатывает исходный шаг, затем выбирает сообщения из `ArrayDeque` в порядке поступления. Если доставка породила ещё сообщение, оно добавляется в хвост. Вызов возвращает `Result` с исходом команды и списком попыток доставки. [CoordinationSession.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L196).

```java
Entry command = process(step);
var deliveries = new ArrayList<Entry>();
ProcessMessage message;
while ((message = queue.poll()) != null) {
    deliveries.add(process(new Step(message.id(), EVENT, message.recipient(), null, null, message, null)));
}
return new Result(command, List.copyOf(deliveries));
```

| Сценарий | Что происходит |
| --- | --- |
| Заказ в `ready`, источник разрешён | `ACTION revise` переводит компанию в `checking`. `EVENT customer_changed` переводит заказ в `preparing`. |
| Связь `orders` пуста | Исходный `revise` отклоняется. Компания остаётся в `verified`, записи `EVENT` нет. |
| Адресат существует, процесс не запущен | Компания уже перешла в `checking`. Отдельная попытка доставки у заказа даёт `PROCESS_NOT_STARTED`. |
| У получателя несколько подходящих стрелок | Сеанс фиксирует `ERROR / AMBIGUOUS_TRANSITION`. Снимок получателя сохраняется, обработка остальных сообщений продолжается. |

В `CoordinationSession.record` поле `parentId` записи `EVENT` берётся из сообщения. Оно указывает на породивший шаг, которым может быть команда или предыдущее событие. Так в журнале прослеживается цепочка даже при нескольких доставках. Очередь хранится в памяти, а границы одной попытки видны по отдельной записи. [Формирование записи](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L443), [JSONL успеха](../../evidence-3-1-2/success.jsonl), [JSONL отказа доставки](../../evidence-3-1-2/rejection.jsonl).

**Что открыть на защите.** Сначала покажите `relatedMatches` и снимок заказчика. Затем в seed укажите `recipientLink` и `sourceLink`. В `execute` покажите последовательную обработку сообщений, а в журнале сопоставьте `id` команды и `parentId` события. Для вопросов о граничных случаях откройте методы `verifiedStateAloneIsInsufficient`, `missingRecipientsRejectTransitionBeforeAnyChange` и `unstartedRecipientDoesNotUndoTheSource`. [CoordinationScenarioTest.java](../../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java#L49), [маршрут демонстрации 3-1-2](../task-3-1-2/plan.md).
