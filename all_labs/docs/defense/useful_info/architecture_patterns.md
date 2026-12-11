# Архитектурные решения и паттерны в заданиях 3-1-1 и 3-1-2

В актуальных профилях архитектура строится вокруг **конфигурируемого движка процессов**. Входы принимают команды, сеанс применяет правила из JSON, журнал фиксирует результат. В 3-1-2 к этой схеме добавляется **координация через внутренние события**. В проекте также сохранён профиль `web` первой редакции с файловым репозиторием и отдельной фабрикой автоматов. Точки входа выбираются профилями одного Maven-проекта. [pom.xml](../../../pom.xml#L95).

## 1. Слоистая архитектура (Layered Architecture) и входной адаптер (Inbound Adapter)

**Определение.** Слоистая архитектура разделяет систему по обязанностям, например на представление, выполнение операций и доступ к данным. Входной адаптер преобразует запрос из внешнего формата в вызов, понятный приложению.

**Где используется.** В `web-3-1-1` браузер общается с Javalin по HTTP. `Task311ApiController` связывает маршруты с командным сервисом и адаптером чтения. `Task311Commands` переводит входной JSON в аргументы сеанса. `CoordinationSession` выполняет проверки и работает с моделями каталога, шаблона и журнала. Консоль `task-3-1-1` вызывает тот же командный сервис. Консоль `coordination` разбирает текстовый ввод и обращается к `CoordinationSession.start` и `action` напрямую.

**Класс и файл.** `Task311WebApplication.start` связывает HTTP-сервер и командный сервис в точке запуска. [Task311WebApplication.java, строка 24](../../../src/main/java/ru/moipis/workflow/web/Task311WebApplication.java#L24).

```java
var controller = new Task311ApiController(scenario.openTask311(journal));
var server = WebServerFactory.create(WebServerFactory.jsonMapper(), DEFAULT_PORT, controller::register);
```

**Класс и файл.** `Task311Commands.submit` после разбора JSON передаёт нормализованную команду исполнителю. [Task311Commands.java, строка 72](../../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java#L72).

```java
return session.submit(kind, argument(command, "userId"), argument(command, "objectId"),
        argument(command, "actionId"), command);
```

Так смена точки входа сохраняет правила проверки переходов. Зависимости собираются вручную в Java. Слоистость здесь практическая: ядро свободно от Javalin, хотя использует `JsonNode` Jackson и конкретный класс журнала. На защите уместна формулировка «слоистая организация с входными адаптерами». [HTTP-контроллер](../../../src/main/java/ru/moipis/workflow/web/Task311ApiController.java#L38), [консоль 3-1-1](../../../src/main/java/ru/moipis/workflow/demo/Task311DemoApplication.java#L17), [консоль 3-1-2](../../../src/main/java/ru/moipis/workflow/demo/CoordinationDemoApplication.java#L17).

## 2. Конфигурируемый конечный автомат (Configurable Finite State Machine)

**Определение.** Конечный автомат описывает поведение системы через набор состояний и правила перехода между ними. В конфигурируемом автомате состояния и переходы задаются данными, а общий алгоритм определяет следующий шаг по текущему состоянию, событию или действию и условиям.

**Где используется.** В обеих работах. `ProcessTemplate` описывает состояния, переходы и предикаты. `CoordinationSession` хранит снимки по ID объекта. По точному `classId` сеанс выбирает шаблон, а по паре «текущее состояние и действие» — переходы-кандидаты.

**Класс и файл.** `CoordinationSession.selectAction` проверяет доступ к текущему этапу и подбирает стрелки из графа. [CoordinationSession.java, строка 308](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L308).

```java
WorkflowAccessPolicy.requireStateAccess(user(step.userId()), state);
var candidates = template.transitions().stream()
        .filter(t -> t.from().equals(state.id()) && t.action().equals(step.action())).toList();
require(!candidates.isEmpty(), "INVALID_ACTION");
```

Далее `evaluate` вычисляет ДНФ для каждого кандидата, а `exactlyOne` требует единственного подходящего перехода. Например, `approve` на согласовании состава и на согласовании оплаты ведёт по разным стрелкам одной таблицы. Этапы хранятся в данных конфигурации, поведение сосредоточено в общем алгоритме. Это способ реализации автомата. Для термина GoF State потребовались бы отдельные объекты состояний, которым делегируется поведение. [Выбор единственного перехода](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L475), [модель шаблона](../../../src/main/java/ru/moipis/workflow/template/model/ProcessTemplate.java), [переходы Б.3](../../../src/main/resources/seed/task-3-1-1.json#L407).

## 3. Внутрисеансовая событийная координация (In-Session Event-Driven Coordination)

**Определение.** При событийной координации один компонент сообщает о произошедшем изменении, а получатель сам определяет реакцию по своим правилам. Внутрисеансовая координация выполняется в пределах одного сеанса приложения.

**Где используется.** В профиле `coordination` задания 3-1-2. Источник объявляет, какое событие отправить и из какой связи взять адресатов. Получатель объявляет собственный переход по имени события, допустимый источник и при необходимости условие. Обе стороны связываются через данные, поэтому реализация процесса компании не вызывает метод конкретного процесса заказа.

**Класс и файл.** `CoordinationSession.process` фиксирует исход перехода, публикует снимок и добавляет сообщения в очередь. [CoordinationSession.java, строка 244](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L244).

```java
Entry entry = record(step, before, after, SUCCESS, null);
processes.put(step.objectId(), after);
queue.addAll(outgoing);
return entry;
```

**Класс и файл.** `CoordinationSession.execute` сначала обрабатывает исходную команду, затем последовательно обрабатывает доставку. [CoordinationSession.java, строка 196](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L196).

```java
Entry command = process(step);
var deliveries = new ArrayList<Entry>();
ProcessMessage message;
while ((message = queue.poll()) != null) {
    deliveries.add(process(new Step(message.id(), EVENT, message.recipient(), null, null, message, null)));
}
```

В примере `revise` отправляет `customer_changed` по связи `orders`. Заказ сверяет отправителя со своей связью `customer`. Успешный переход источника и попытка доставки имеют отдельные журнальные записи, связанные через `parentId`. Доставка адресная, синхронная в пределах команды и обрабатывается по FIFO в памяти. Это событийное взаимодействие с явной маршрутизацией. Подписки Observer, внешний брокер и постоянная очередь в данном решении отсутствуют. [Поиск получателей](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L419), [проверка входящего события](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L339), [правило отправки в JSON](../../../src/main/resources/seed/coordination-3-1-2.json#L247).

## 4. Type Object — класс предметной области как данные

**Определение.** Type Object выносит свойства, общие для объектов одного типа, в отдельное описание. Каждый экземпляр ссылается на это описание и хранит собственные значения. Новые предметные типы можно описывать данными.

**Где используется.** В модели готовых объектов обоих заданий. У `ConfiguredObject` есть ID класса. Определение этого класса, его параметры и родитель хранятся в `ObjectClassDefinition`. Разные предметные классы представлены одной Java-записью.

**Класс и файл.** `ConfiguredObject`, объявление записи. [ConfiguredObject.java, строка 10](../../../src/main/java/ru/moipis/workflow/engine/ConfiguredObject.java#L10).

```java
public record ConfiguredObject(String id, String classId, Map<String, JsonNode> values,
                               Map<String, List<String>> links) {
```

**Класс и файл.** `CatalogService.getEffectiveParameters` обходит цепочку от корневого класса к потомку и накладывает определения параметров. [CatalogService.java, строка 52](../../../src/main/java/ru/moipis/workflow/catalog/CatalogService.java#L52).

```java
for (ObjectClassDefinition definition : getLineage(classId).reversed()) {
    for (ParameterDefinition parameter : definition.parameters()) {
        ParameterDefinition inherited = effective.get(parameter.id());
```

После проверки совместимости типа сервис кладёт определение в карту по ID параметра. Поэтому `office_order` получает предел 500 для `quantity` вместо 10 000 у общего заказа, а механизм `in_range` остаётся общим. Наследование здесь относится к определениям параметров. Шаблон в актуальных профилях подбирается по точному классу. [Определение класса](../../../src/main/java/ru/moipis/workflow/catalog/model/ObjectClassDefinition.java), [параметры office_order](../../../src/main/resources/seed/task-3-1-1.json#L69).

## 5. Strategy — выбор алгоритма агрегации по конфигурации

**Определение.** Strategy выделяет взаимозаменяемые алгоритмы за общим контрактом. Вызывающий код выбирает нужную реализацию и использует её через этот контракт.

**Где используется.** В 3-1-2, когда условие проверяет процессы нескольких объектов по именованной связи. Сеанс вычисляет проверку для отдельного процесса, а стратегия определяет, как объединить эти проверки.

**Класс и файл.** Вложенный интерфейс `CoordinationSession.Aggregation` и реестр `AGGREGATIONS`. [CoordinationSession.java, строка 73](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L73).

```java
@FunctionalInterface
private interface Aggregation {
    boolean matches(List<String> objects, java.util.function.Predicate<String> predicate);
}

private static final Map<String, Aggregation> AGGREGATIONS =
        Map.of("all", (objects, predicate) -> objects.stream().allMatch(predicate));
```

Метод `relatedMatches` выбирает функцию через `AGGREGATIONS.get(related.aggregate())`. Перед её вызовом сеанс проверяет, что список связей непустой. Реализована одна стратегия, `all`. Чтобы добавить `any`, нужно добавить функцию в реестр и разрешить её имя в `RelatedProcess`. Код проверки отдельного объекта остаётся общим. [CoordinationSession.relatedMatches](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L379), [RelatedProcess.java](../../../src/main/java/ru/moipis/workflow/condition/model/RelatedProcess.java#L3).

## 6. Адаптер модели чтения (Read Model Adapter) и объект передачи данных (Data Transfer Object, DTO)

**Определение.** Адаптер переводит данные или вызовы из одного интерфейса в форму, которую ожидает другой. DTO — структура для передачи данных через границу приложения, например в HTTP-ответе. Она задаёт поля, которые нужны получателю.

**Где используется.** В `web-3-1-1`. Для чтения `Task311QueryAdapter` преобразует внутренние данные в модели HTTP-ответа. Для изменения процесса контроллер отправляет команды в `Task311Commands.submit`. Это раздельные пути чтения и записи в одном сеансе.

**Класс и файл.** `Task311QueryAdapter.process` собирает граф из шаблона и добавляет ID текущего состояния. [Task311QueryAdapter.java, строка 81](../../../src/main/java/ru/moipis/workflow/web/Task311QueryAdapter.java#L81).

```java
return new ProcessGraphDto(template.id(), template.title(), currentStateId(objectId),
        template.states().stream().map(state -> new ProcessGraphDto.StateDto(state.id(), state.title(),
                state.initial(), state.terminal(), false)).toList(),
        template.transitions().stream().map(transition -> new ProcessGraphDto.TransitionDto(
                transition.from(), transition.action(), transition.to(),
                actionTitle(template, transition.action()))).toList());
```

Браузер получает только то, что нужно для графа: узлы, рёбра, подписи и активный этап. Это DTO-проекция поверх того же сеанса. Отдельной модели хранения чтения здесь нет, поэтому на защите достаточно говорить об адаптере чтения и DTO. [ProcessGraphDto.java](../../../src/main/java/ru/moipis/workflow/web/dto/ProcessGraphDto.java), [маршруты чтения и записи](../../../src/main/java/ru/moipis/workflow/web/Task311ApiController.java#L38).

## 7. Repository и фабрика (Factory) в профиле первой редакции

### Repository — доступ к данным через контракт

**Определение.** Repository предоставляет приложению операции чтения и сохранения данных через общий интерфейс. Реализация инкапсулирует работу с конкретным хранилищем.

**Классы и файлы.** `DefaultWorkflowEngine` зависит от интерфейса `Repository`. В `WebApplication.start` к нему подключают `FileRepository`. Вызов `commit` применяет изменение объекта и добавляет запись истории к сохраняемому снимку. [DefaultWorkflowEngine.java](../../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java#L261), [Repository.java](../../../src/main/java/ru/moipis/workflow/repository/Repository.java#L10), [FileRepository.java, строка 116](../../../src/main/java/ru/moipis/workflow/repository/file/FileRepository.java#L116).

```java
ObjectChange prepared = copy(change, ObjectChange.class);
StoreData committed = update(snapshot -> ObjectChangeApplier.apply(snapshot, prepared, clock));
return committed.history().getLast();
```

В актуальных профилях `CoordinationScenario.open` передаёт уже прочитанный каталог в `TemplateCatalogService.getTemplates`. Снимки процессов хранятся в сеансе, результаты идут в `CoordinationJournal`. [CoordinationScenario.java, строка 75](../../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java#L75), [CoordinationJournal.java](../../../src/main/java/ru/moipis/workflow/engine/CoordinationJournal.java#L42).

### Фабрика (Factory) — сборка автомата из шаблона

**Определение.** Фабрика берёт на себя создание и настройку объекта. Вызывающий код передаёт исходные данные и получает готовый объект через согласованный интерфейс.

**Классы и файлы.** `DefaultStateMachineFactory.create` получает конфигурацию и вычислитель, собирает автомат и регистрирует переходы. `DefaultWorkflowEngine` использует интерфейс `StateMachineFactory` при создании `ObjectRuntime`. [DefaultStateMachineFactory.java, строка 20](../../../src/main/java/ru/moipis/workflow/statemachine/factory/DefaultStateMachineFactory.java#L20), [DefaultWorkflowEngine.java, строка 219](../../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java#L219).

```java
StateMachine machine = new DefaultStateMachine(initial,
        (condition, event) -> evaluator.evaluate(condition, predicates, event.context()));
for (StateDefinition state : configuration.template().states()) {
    if (!state.id().equals(initial.id())) {
        machine.addState(state);
    }
}
configuration.template().transitions().forEach(machine::addTransition);
return machine;
```

Фабрика скрывает детали сборки от движка первой редакции. В режимах защиты текущий снимок и алгоритм выбора перехода поддерживает `CoordinationSession`.

## 8. Сверка с § 5 файла task_3-1-1.md

В [задании](../../../../tasks/task_3-1-1.md#L678) схемы § 5 названы рекомендациями. Для Б.3 выбран механизм наследования параметров. Поэтому Strategy для обхода объектов состава в 3-1-1 не требуется. Проверка связанных процессов с агрегатором появилась в 3-1-2. [Условия по составу в задании](../../../../tasks/task_3-1-1.md#L421).

| Пункт задания | Как реализовано |
| --- | --- |
| § 5.1. **Type Object** | Реализован. `ConfiguredObject.classId` ссылается на `ObjectClassDefinition`, а `CatalogService` собирает эффективные параметры. |
| § 5.2. **Табличный конечный автомат (Table-Driven Finite State Machine)** | Реализован. `ProcessTemplate` хранит правила, `ProcessSnapshot` — текущий этап конкретного объекта, `CoordinationSession.selectAction` выбирает переход. |
| § 5.3. **Interpreter** | ДНФ интерпретируется. В предложенной схеме выражения сами реализуют общий контракт. В проекте выражение хранится как группы литералов, а обход и вычисление вынесены в `CoordinationSession.evaluate` и `DefaultConditionEvaluator.evaluatePredicate`. |
| § 5.4. **Strategy** | В 3-1-1 выбран вариант с наследованием. В 3-1-2 имя стратегии берётся из предиката, а `AGGREGATIONS` сопоставляет `all` с функцией. |
| § 5.5. **Command** | Запрос представлен данными. `Task311Commands.submit` его разбирает, внутренний `Step` переносит аргументы, а `CoordinationSession.process` выбирает алгоритм по типу шага. В схеме GoF объекты `Start` и `Action` сами реализуют `execute()`; таких объектов в проекте нет. |
| § 5.6. **Внедрение зависимостей (Dependency Injection)** | Реализовано через конструктор. Сеанс получает конкретный `CoordinationJournal`, а движок профиля `web` принимает зависимости через интерфейсы `Repository`, `ConditionEvaluator` и `StateMachineFactory`. Пара `AuditLog` / `MemoryLog` из задания служит примером. |

**Определение Interpreter.** Interpreter представляет правила небольшого языка через объекты выражений и задаёт общий способ их вычисления. Составные выражения вычисляют вложенные выражения в заданном контексте.

**Как вычисляется ДНФ в проекте.** `DnfCondition` хранит список групп, `ConditionLiteral` — ID предиката и признак отрицания. В `CoordinationSession.evaluate` вычислитель выбирается по типу предиката, затем применяется отрицание. [DnfCondition.java](../../../src/main/java/ru/moipis/workflow/condition/model/DnfCondition.java), [ConditionLiteral.java](../../../src/main/java/ru/moipis/workflow/condition/model/ConditionLiteral.java), [CoordinationSession.java, строка 360](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L360).

```java
boolean value = predicate.relatedProcess() == null
        ? evaluator.evaluatePredicate(predicate, context)
        : relatedMatches(predicate, object);
if (literal.negated()) value = !value;
```

**Определение Command.** Command упаковывает запрос в объект, который хранит параметры операции и предоставляет общий метод её запуска. Вызывающий код может передать, отложить или выполнить команду через этот контракт.

**Фрагмент обработки команд.** `CoordinationSession.Step` — запись с данными. Посмотрите на ветвление по `step.kind()` в `planStep`. [CoordinationSession.java, строка 59](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L59), [метод planStep](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L255).

```java
private record Step(String id, Kind kind, String objectId, String userId, String action,
                    ProcessMessage message, JsonNode command) {}
```

**Определение внедрения зависимостей (Dependency Injection).** Компонент получает нужные объекты извне, например через конструктор. Создание и связывание зависимостей выполняет код, который собирает приложение.

**Фрагмент внедрения журнала.** `CoordinationScenario.openTask311` создаёт журнал и передаёт его при сборке, а конструктор `CoordinationSession` сохраняет полученный экземпляр. [CoordinationScenario.java, строка 63](../../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java#L63), [CoordinationSession.java, строка 93](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L93).

```java
this.journal = journal;
```

## Короткий ответ для защиты

> В актуальной версии у нас слоистое приложение с общим исполнителем для веба и консоли. Предметные классы описаны как данные по Type Object. Процесс исполняется как конечный автомат, правила которого читаются из конфигурации. В 3-1-2 есть стратегия all для проверки связанных процессов и внутренняя очередь для доставки адресных событий. Repository и фабрику автоматов можно показать на примере первой редакции с файловым хранилищем.
