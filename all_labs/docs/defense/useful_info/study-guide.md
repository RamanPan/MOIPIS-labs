# Подготовка к защите работ 3-1-1, 3-1-2 и 3-2

## 1. Общая идея проекта

Система исполняет процессы, заданные в JSON. В конфигурации описывают виды объектов, их параметры, пользователей, роли и графы процессов. На вход подают команду с идентификатором пользователя и объекта. Движок по текущему состоянию и правилам находит переход, фиксирует результат и при необходимости доставляет сообщения связанным процессам. По журналу можно объяснить, кто что сделал, какое правило остановило переход и почему изменилось состояние другого объекта. [Задание 3-1-1](../../../tasks/task_3-1-1.md#21-конфигурация) · [Общий исполнитель, `CoordinationSession`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

| Работа | Что требуется | Что показать в этом проекте |
| --- | --- | --- |
| **3-1-1. Бизнес-логика одного процесса** | Вариант объектной модели, готовые объекты, шаблон процесса, роли, условия в ДНФ, запуск и действия, аудит успехов, отказов и ошибок. Выбрано наследование классов. | Вариант Б.3, обработка заказа на поставку. В шаблоне 10 состояний и 19 переходов. Офисный заказ переопределяет предел количества до 500. Согласование оплаты при 40% проходит по офисной ветви ДНФ. [Задание](../../../tasks/task_3-1-1.md) · [Отчёт](report/md-format/report-3-1-1.md) · [Конфигурация](../../src/main/resources/seed/task-3-1-1.json) |
| **3-1-2. Взаимодействующие процессы** | Добавить именованные связи объектов, условия по состоянию и последнему действию связанных процессов и адресные события с очередью доставки. | Заказ ждёт одобрения компании. Действие `revise` компании возвращает готовый заказ на подготовку через `customer_changed`. Команда компании и попытка доставки видны отдельно. [Задание](../../../tasks/task_3-1-2.md) · [Отчёт](report/md-format/report-3-1-2.md) · [Конфигурация](../../src/main/resources/seed/coordination-3-1-2.json) |
| **3-2. Восстановление процесса ТОР по журналу** | Вывести модель из выбранного журнала, воспроизвести его записи, расширить движок общими механизмами и сохранить совместимость с предыдущими работами. | Вариант 3, насосы и компрессоры СУГ. Строгий состав «агрегат, двигатель, подшипниковый узел», циклическое обслуживание, замеры, наследование шаблона, роли переходов и метаданные аудита. Пять строк журнала включают повторные циклы насоса НС-704 и компрессора КМ-319. [Задание](../../../tasks/task_3-2.md) · [Образец журнала](../../../tasks/tor_samples/03_pumps_compressors_gost_54982.md) · [Отчёт](report/md-format/report-3-2.md) · [Модель](../../src/main/resources/seed/tor-3-2.json) · [Команды](../../src/main/resources/seed/tor-3-2-commands.json) |

### Как проект развивался по Git

Путеводитель описывает код на `318f0b3`. Исторические версии изучены по локальным ссылкам Git. В старых коммитах модуль назывался `lab1`, после `884548f` он называется `all_labs`. Все относительные ссылки ниже ведут к текущим файлам.

| Срез | Что видно по изменениям |
| --- | --- |
| `66480bc`, `936b33c`, `30c24e8`, `d72e617`, `347e2c3` | Ранний фундамент. Сначала появились каталог классов и шаблоны, затем вычислитель условий, автомат с очередью и файловый движок. Этот путь сохранён в профиле курсовой. [Текущая архитектура](../architecture.md) |
| `a2b50bf` (`origin/task-3-1-2`) | Появился отдельный сеанс для готовых объектов с именованными связями, предикатами связанных процессов, доставкой событий и JSONL. [Отчёт 3-1-2](report/md-format/report-3-1-2.md) |
| `c324c36` | Актуальный учебный режим 3-1-1 добавлен **после** появления сеанса 3-1-2. Он использует этот сеанс с ограничениями задания и своим разбором JSON-команд. Вершина локальной ссылки `origin/task-3-1-1` — `aef45eb`, поздний коммит с интеграционными тестами, поэтому для выделения реализации 3-1-1 полезнее смотреть `c324c36`. [Командный вход](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) · [Отчёт 3-1-1](report/md-format/report-3-1-1.md) |
| `4c4842e`, `3a5293e` (`origin/task-3-2`) | Расширили сеанс для ТОР и добавили конфигурацию, сценарий, веб-режим, тесты, отчёт и диаграммы. Следом `84854de` упростил общие пути исполнения, в том числе вынес общий обход ДНФ. `318f0b3` добавил внешние HTTP-тесты ТОР. [Краткая памятка](task-3-2/implementation-changes.md) · [HTTP-автотесты ТОР](../../../integration-autotests/src/test/java/ru/moipis/workflow/autotests/TorBlackBoxTest.java) |

Для просмотра исторических изменений из корня репозитория достаточно команд чтения:

```text
git branch -avv
git show --stat c324c36
git show --stat origin/task-3-1-2
git show --stat 4c4842e
git diff 4c4842e 84854de -- lab1/src/main/java
```

## 2. Архитектура

### Точки входа и путь команды

| Профили Maven | Как команда доходит до исполнителя |
| --- | --- |
| `task-3-1-1`, `web-3-1-1` | `Task311DemoApplication.main` читает строки, а `Task311ApiController.command` читает HTTP-тело на `POST /api/commands`. Оба вызывают `Task311Commands.submit(String)`. Он передаёт распознанную команду и исходный JSON в сеанс. [Консоль](../../src/main/java/ru/moipis/workflow/demo/Task311DemoApplication.java) · [Контроллер](../../src/main/java/ru/moipis/workflow/web/Task311ApiController.java) · [Разбор](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) |
| `coordination`, `web-3-1-2` | Консоль читает текстовые `start` и `action`, контроллер принимает JSON на `POST /api/coordination/commands`. Оба вызывают `CoordinationSession.start/action` и получают результат команды и доставок. [Консоль](../../src/main/java/ru/moipis/workflow/demo/CoordinationDemoApplication.java) · [Контроллер](../../src/main/java/ru/moipis/workflow/web/CoordinationWebController.java) |
| `tor`, `web-3-2` | `TorDemoApplication.run` читает сценарий команд с ожидаемыми исходами. `TorWebController.submit` читает JSON на `POST /api/tor/commands`. Обе точки используют `CoordinationSession.submit(Command)`. [Консоль](../../src/main/java/ru/moipis/workflow/demo/TorDemoApplication.java) · [Контроллер](../../src/main/java/ru/moipis/workflow/web/TorWebController.java) |
| `web`, запуск без профиля | `WebApplication` и `DemoApplication` собирают файловый режим с `DefaultWorkflowEngine`, `ObjectRuntime`, `StateMachineFactory` и `FileRepository`. У объекта есть сохраняемый снимок. Рабочий автомат создаётся при первом обращении к объекту. [Веб-запуск](../../src/main/java/ru/moipis/workflow/web/WebApplication.java) · [Консоль](../../src/main/java/ru/moipis/workflow/demo/DemoApplication.java) · [Движок, `send`](../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java) |

```mermaid
flowchart LR
    Entry["Консоль или HTTP"] --> Session["CoordinationSession"]
    Config["JSON-сценарий"] --> Open["CoordinationScenario.open"]
    Open --> Session
    Session --> Catalog["CatalogService"]
    Session --> DNF["DefaultConditionEvaluator"]
    Session --> Memory["Снимки процессов и текущие значения"]
    Session --> Queue["FIFO событий внутри сеанса"]
    Queue --> Session
    Session --> Audit["CoordinationJournal → JSONL"]
```

Диаграмма относится к трём лабораторным профилям. При чтении веб-контроллеры собирают представление из снимков и каталога. Например, `Task311QueryAdapter.process` соединяет граф шаблона с текущим состоянием объекта, а `CoordinationSession.view` для ТОР также возвращает допустимые по ролям действия и редактируемые поля. Проверка самих условий происходит при выполнении команды, поэтому видимая кнопка может дать отказ по ДНФ. [Адаптер чтения](../../src/main/java/ru/moipis/workflow/web/Task311QueryAdapter.java) · [Сеанс, `view`, `selectAction`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

### Пакеты и данные

| Пакет | За что отвечает |
| --- | --- |
| `catalog`, `catalog.model` | Определения классов, полей, ролей и пользователей. `CatalogService` обходит иерархию и собирает эффективные параметры. [Код](../../src/main/java/ru/moipis/workflow/catalog/CatalogService.java) |
| `template`, `template.model` | `ProcessTemplate`, состояния, действия, обычные и событийные переходы. `TemplateCatalogService` проверяет ссылки и подготавливает шаблоны. [Модель](../../src/main/java/ru/moipis/workflow/template/model/ProcessTemplate.java) · [Каталог шаблонов](../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java) |
| `condition`, `condition.model` | Предикаты, литералы и группы ДНФ. `DefaultConditionEvaluator` вычисляет локальные предикаты и общий результат групп. Сеанс подставляет вычисление связанных предикатов. [Вычислитель](../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java) · [Сеанс, `evaluate`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) |
| `engine` | Загрузка сценария, выполнение шага, состояние сеанса, права, индекс состава и журнал. Здесь же расположен отдельный файловый исполнитель `DefaultWorkflowEngine`. [Сценарий](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java) · [Сеанс](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Файловый исполнитель](../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java) |
| `statemachine` и подпакеты | Низкоуровневый автомат файлового режима, его фабрика, обработчики, события и очередь worker. [Автомат](../../src/main/java/ru/moipis/workflow/statemachine/DefaultStateMachine.java) · [Фабрика](../../src/main/java/ru/moipis/workflow/statemachine/factory/DefaultStateMachineFactory.java) |
| `repository`, `repository.file` | Контракт и реализация файлового хранения для раннего пути. Общий DTO `StoreData` также используется как каталог в JSON-сценарии лабораторных. [Хранилище](../../src/main/java/ru/moipis/workflow/repository/file/FileRepository.java) · [Снимок](../../src/main/java/ru/moipis/workflow/repository/model/StoreData.java) |
| `demo`, `web`, `web.dto` | Сборка приложения, консольные сценарии, HTTP-маршруты и формы ответа. [Точки входа в Maven](../../pom.xml) · [Сборка HTTP-сервера](../../src/main/java/ru/moipis/workflow/web/WebServerFactory.java) · [Карта пакетов](../packages.md) |

В памяти сеанса есть карты объектов и пользователей по ID, карта эффективных шаблонов по ID класса, `processes` с парами `(stateId, lastActionId)` по ID объекта, отдельная карта текущих значений `values`, индекс состава и очередь `ProcessMessage`. Снимок процесса появляется при запуске. Один и тот же шаблон может обслуживать много объектов с независимыми снимками. `view` выдаёт копии значений, журнал читается из файла. [Сеанс, поля, конструктор, `view`, `planStep`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

Конфигурация задаёт предметные идентификаторы, пределы, граф, разрешённые роли и маршруты. Код реализует поиск дуги, сравнение значений, выбор получателя и запись шага. Замена предела температуры насоса делается в JSON. Поддержка нового оператора сравнения требует изменения механизма вычисления. [Модель ТОР](../../src/main/resources/seed/tor-3-2.json) · [Вычислитель, `evaluatePredicate`](../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java)

## 3. Ключевые механизмы

### 3.1. Загрузка конфигурации

**Зачем.** Перед исполнением нужно превратить описание в проверенную модель и быстро находить объекты и шаблоны по ID.

**Алгоритм.** `CoordinationScenario.task311/demo/tor` открывают соответствующий ресурс. `read` десериализует JSON через Jackson. Далее `open` собирает `CatalogService`, запрашивает проверенные снимки шаблонов у `TemplateCatalogService.getTemplates`, подставляет defaults в нужном режиме, проверяет типы значений и уникальность ID объектов. Вторым проходом проверяются адресаты обычных ссылок, затем строятся индекс состава и карта шаблонов по классам. В `openTask311` отдельно запрещены событийные дуги, отправки и предикаты связанных процессов. Согласованность всех пар отправитель–получатель заранее не выводится из графа. Например, число начальных состояний для сеанса проверяется при `start`. [Сценарий, `read`, `open`, `openTask311`](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java) · [Валидация шаблонов, `indexTemplates`, `validateReferences`](../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java) · [Проверка старта, `planStep`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
return new ObjectMapper().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
        .readValue(input, CoordinationScenario.class);
```

**Пример.** `tor-3-2.json` содержит каталог, готовые объекты, флаг наследования шаблона, состав и описание полей метаданных. При опечатке в ID двигателя, указанном в составе, открытие сценария завершится ошибкой. Замер выше предела температуры загрузке не мешает, если его тип корректен. [Конфигурация](../../src/main/resources/seed/tor-3-2.json) · [`CompositionIndex`](../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java) · [`ParameterValues.validate`](../../src/main/java/ru/moipis/workflow/engine/ParameterValues.java)

### 3.2. Классы объектов и наследование

**Зачем.** Общие параметры задаются один раз, а подклассы добавляют поля или уточняют допуски. Класс предметной области определяется записью с ID и `parentId`. Объект хранит `classId` и конкретные значения.

**Алгоритм.** `CatalogService.getLineage` идёт от класса к корню и обнаруживает циклы. `getEffectiveParameters` обходит эту цепочку в обратном порядке. Новый ID добавляется, совпавший ID полностью заменяет определение родителя при совпадении типа. `isInstanceOf` признаёт сам класс и его предков. При загрузке 3-1-1 и сценария ТОР default заполняет только отсутствующий ключ. Явный JSON `null` сохраняется. [Модель класса](../../src/main/java/ru/moipis/workflow/catalog/model/ObjectClassDefinition.java) · [`CatalogService.getEffectiveParameters/getLineage/isInstanceOf`](../../src/main/java/ru/moipis/workflow/catalog/CatalogService.java) · [`CoordinationScenario.open`](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java)

Фрагмент `getEffectiveParameters` после проверки, что тип переопределённого параметра совпадает:

```java
effective.put(parameter.id(), parameter);
```

**Пример.** В Б.3 цепочка `order → standard_order → office_order` даёт офисному заказу срок поставки по умолчанию 14 дней и собственный диапазон количества 1–500. Готовый заказ `demo-office-quantity-700` имеет целое значение 700, поэтому загружается. `approve` на согласовании состава отклоняется предикатом диапазона. [Б.3](../../src/main/resources/seed/task-3-1-1.json) · [Проверки наследования, `Task311ConfigurationTest`](../../src/test/java/ru/moipis/workflow/engine/Task311ConfigurationTest.java) · [Проверка маршрута, `processesTheRouteAndLogsAllOutcomes`](../../src/test/java/ru/moipis/workflow/engine/Task311CommandsTest.java)

### 3.3. Составность и связи объектов

**Зачем.** Обычная ссылка даёт доступ к связанному объекту. Строгий состав дополнительно описывает, какому оборудованию принадлежит физический узел и какие узлы должны у него быть.

**Алгоритм.** В 3-1-2 объект задаёт `links: имя → список ID`. Направления независимы. В 3-2 `CompositionIndex` проверяет определения слотов, владельцев, соответствие классов, точное число узлов, отсутствие повторных назначений и циклов. При построении индекса добавляются прямые ссылки по имени слота и обратная `owner`. Конфликт имени с обычной ссылкой отклоняется. `targets` ищет связь в индексе состава и использует обычную ссылку, если такой записи в индексе нет. [`ConfiguredObject.linkedObjects`](../../src/main/java/ru/moipis/workflow/engine/ConfiguredObject.java) · [`CompositionIndex`, конструктор, `add`, `targets`](../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java)

```java
require(parents.putIfAbsent(id, owner.id()) == null, "Duplicate node or owner: " + id);
add(node, "owner", List.of(owner.id()));
```

**Пример.** В 3-1-2 `order-1.customer` указывает на `company-1`, а `company-1.orders` явно указывает обратно. В ТОР прямое назначение НС-704 → ЭД-41 в слоте `motor` автоматически даёт ЭД-41 связь `owner` с НС-704. Повторно назначить ЭД-41 другому агрегату нельзя. [Связи заказа](../../src/main/resources/seed/coordination-3-1-2.json) · [Состав ТОР](../../src/main/resources/seed/tor-3-2.json) · [`CoordinationCompositionTest.validatesCountClassExclusiveOwnershipOrdinaryLinksAndCycles`](../../src/test/java/ru/moipis/workflow/engine/CoordinationCompositionTest.java)

### 3.4. Шаблоны и экземпляры процессов

**Зачем.** Шаблон описывает общие правила жизни объекта. Экземпляр хранит, где конкретный объект находится сейчас и что пользователь сделал с ним последним.

**Алгоритм.** `TemplateCatalogService.indexTemplates` запрещает несколько собственных шаблонов для одного класса. `templatesByClass` строит карту. В обычной конфигурации 3-1-1 и 3-1-2 требуется точное совпадение класса. С `inheritTemplates` приоритет получает собственный шаблон, иначе выбирается ближайший предок с шаблоном. При `start` сеанс проверяет объект, отсутствие ранее запущенного процесса, наличие шаблона, роль и единственное начальное состояние. Он планирует снимок с `lastActionId = null`. Повторный запуск отклоняется, в том числе после достижения финального состояния. [`ProcessTemplate`](../../src/main/java/ru/moipis/workflow/template/model/ProcessTemplate.java) · [`TemplateCatalogService.templatesByClass/findForClass`](../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java) · [`CoordinationSession.planStep`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
StateDefinition initial = exactlyOne(template.states().stream()
        .filter(StateDefinition::initial).toList(), "INVALID_INITIAL_STATE", ERROR);
return new StepPlan(new ProcessSnapshot(initial.id(), null), List.of(), null);
```

**Пример.** У офисного заказа Б.3 шаблон привязан к `office_order`. В ТОР насос и компрессор находят один шаблон через предка, оба стартуют в `operating`, затем проходят обслуживание независимо. Допуск `in_range` берётся по фактическому классу. При 61 °C насос с пределом 60 получает отказ, компрессор с пределом 80 при готовых узлах принимается. [Б.3](../../src/main/resources/seed/task-3-1-1.json) · [ТОР](../../src/main/resources/seed/tor-3-2.json) · [`TorScenarioTest.temperatureLimitComesFromTheActualSubtypeAndRolesComeFromTheArc`](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java)

### 3.5. Конечные автоматы

**Зачем.** Состояние определяет, какие действия возможны и к чему они ведут. Например, одно и то же действие `approve` встречается на нескольких этапах согласования и имеет разный смысл в каждом.

**Алгоритм.** `StateDefinition` описывает состояние и признаки `initial` и `final` в JSON. В `TransitionDefinition` заданы `from`, `action`, `to`, условие, отправки и роли. Для событий есть `EventTransitionDefinition` со связью допустимого источника. `planStep` ищет текущую вершину, отказывает в финальной и направляет выбор в `selectAction` или `selectEvent`. `outgoingActions` выбирает дуги текущей вершины. В ТОР граф циклический, поэтому нормальная приёмка возвращает тот же экземпляр в `operating`. [Состояние](../../src/main/java/ru/moipis/workflow/template/model/StateDefinition.java) · [Дуга действия](../../src/main/java/ru/moipis/workflow/template/model/TransitionDefinition.java) · [Дуга события](../../src/main/java/ru/moipis/workflow/template/model/EventTransitionDefinition.java) · [Сеанс, `planStep`, `outgoingActions`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
return template.transitions().stream().filter(t -> t.from().equals(state.id()));
```

**Пример.** В Б.3 `complete` из `registration` ведёт в `composition_approval`, а `complete` из `execution` при выполнении условий ведёт в финальное `completed`. Учебный сеанс интерпретирует этот граф по данным. В отдельном файловом режиме `DefaultStateMachine` индексирует дуги по `StateEventKey`, а `planEvent` выбирает переход и обработчик. [Граф Б.3](../../src/main/resources/seed/task-3-1-1.json) · [`DefaultStateMachine.addTransition/planEvent`](../../src/main/java/ru/moipis/workflow/statemachine/DefaultStateMachine.java)

### 3.6. Команды и выбор перехода

**Зачем.** Команда выражает намерение пользователя. Движок выбирает допустимый результат и сохраняет причину любого отказа, который обработал сеанс.

**Алгоритм действия.** Вход преобразует запрос в шаг. `process` читает прежний снимок, `planStep` проверяет объект и запущенный процесс. `selectAction` проверяет права этапа, отбирает исходящие по ID действия, фильтрует роли дуг, вычисляет условия. Ноль исходящих дуг даёт `INVALID_ACTION`, отсутствие доступных по роли — `ACCESS_DENIED`, ложные условия всех оставшихся дуг — `CONDITION_NOT_MET`. Две подходящие дуги дают `ERROR / AMBIGUOUS_TRANSITION`. Один подходящий переход создаёт план нового снимка и сообщений. `process` сначала записывает успех, затем публикует план. Отказы и ошибки выбора оставляют прежний снимок. В 3-1-1 повреждённый или неполный вход также попадает в журнал как `INVALID_COMMAND`. [`Task311Commands.submit`](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) · [`CoordinationSession.process/planStep/selectAction/exactlyOne`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
if (matches.size() > 1) {
    throw new StepFailure(ERROR, "AMBIGUOUS_TRANSITION");
}
return matches.getFirst();
```

**Пример входа 3-1-1** для Б.3. Сначала выполнится запуск, затем регистрация будет закрыта действием `complete`.

```jsonl
{"type":"start","userId":"user_manager","objectId":"demo-office-valid"}
{"type":"action","userId":"user_manager","objectId":"demo-office-valid","actionId":"complete"}
```

Две истинные группы ДНФ одной дуги означают один подходящий переход. Два подходящих перехода с одинаковыми `from` и `action` означают неоднозначность. [Конфигурация Б.3](../../src/main/resources/seed/task-3-1-1.json) · [`Task311CommandsTest.distinguishesMultipleDnfGroupsFromMultipleTransitions`](../../src/test/java/ru/moipis/workflow/engine/Task311CommandsTest.java)

### 3.7. Проверка ролей

**Зачем.** Один объект обслуживают разные участники. По каждому действию нужно различать статус процесса и полномочия исполнителя.

**Алгоритм.** Сеанс находит пользователя по каталогу. При запуске требуется пересечение его ролей с `createRoles` шаблона. При действии проверяется пересечение ролей с `state.roles`, затем при непустом `transition.roles` требуется пересечение и с этим набором. Внутри каждого набора достаточно одной роли. Пустой набор у дуги означает отсутствие дополнительного ограничения. При доставке события проверяются источник, состояние и условие событийной дуги, поскольку пользовательскую команду на источнике уже проверили. [`WorkflowAccessPolicy.hasRole/requireStateAccess`](../../src/main/java/ru/moipis/workflow/engine/WorkflowAccessPolicy.java) · [`CoordinationSession.selectAction/allows/selectEvent`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
return transition.roles().isEmpty() || WorkflowAccessPolicy.hasRole(user, transition.roles());
```

**Пример.** В `operating` агрегата ТОР действие `begin` разрешено дугой роли `mechanic`. Егоров с ролью `reviewer` получает `ACCESS_DENIED`, Морозов может начать ТОиР. В `inspection` Егоров может выполнить `accept` при истинном условии. [Роли и дуги ТОР](../../src/main/resources/seed/tor-3-2.json) · [Проверка роли дуги](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java)

### 3.8. Предикаты и ДНФ

**Зачем.** Предикат отвечает на один вопрос, например входит ли количество в диапазон. ДНФ позволяет описать несколько допустимых вариантов выполнения перехода.

**Алгоритм.** Локальный предикат получает фактический класс и значения из `ConditionContext`. Предикат класса вызывает `CatalogService.isInstanceOf`. Для параметра поддерживаются `filled`, сравнения и `in_range` с учётом типа. `filled` считает пустую строку заданной, а отсутствующее значение и `null` дают ложь. Если в 3-1-1 параметра нет в классе, корректный предикат по нему тоже даёт ложь. `in_range` включает границы и берёт определение фактического класса. Затем `evaluateDnf` вычисляет литералы внутри каждой группы как «И» с учётом `negated`, а группы объединяет через «ИЛИ». Условие `null` истинно. При наличии callback вычислитель собирает ложные литералы посещённых групп до первой истинной группы. Это используется в пояснении отказа. [`DefaultConditionEvaluator.evaluatePredicate/evaluateDnf`](../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java) · [`CoordinationSession.evaluate/describe`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
boolean value = predicateMatches.test(literal.predicateId());
if (literal.negated() == value) {
    matches = false;
    if (onFailure == null) {
        break;
    }
    onFailure.accept(groupIndex, literal);
}
```

Здесь положительный литерал ложен при `value = false`, отрицательный — при `value = true`. `!=` проверяет заданное значение, а `negated` инвертирует уже полученный результат предиката. Поэтому при отсутствии значения эти конструкции могут дать разные результаты. [Модель литерала](../../src/main/java/ru/moipis/workflow/condition/model/ConditionLiteral.java) · [Тесты отрицания и отсутствия](../../src/test/java/ru/moipis/workflow/engine/Task311ConfigurationTest.java)

**Пример.** На согласовании оплаты в Б.3 обе группы требуют допустимую сумму и `НЕ block_reason_filled`. Первая допускает предоплату `≤ 30`. Во второй для `office_order` предел повышен до 50. При офисной предоплате 40 и выполненных общих требованиях первая группа ложна, вторая истинна. Офисный заказ с предоплатой до 30 может удовлетворять обеим группам одной дуги. [Дуга `payment_approval → execution_decision`](../../src/main/resources/seed/task-3-1-1.json#L503)

### 3.9. Взаимодействие процессов

**Зачем.** У каждого объекта свой жизненный цикл. Иногда нужно дождаться факта из чужого процесса, а иногда — сразу отреагировать на изменение в нём.

**Алгоритм.** Есть два способа. При проверке условия `evaluate` читает актуальные снимки связанных объектов через `relatedMatches`. Это чтение не изменяет связанный процесс. При отправке события успешно выполненная дуга создаёт адресное сообщение. У получателя `selectEvent` заново выбирает подходящую дугу по своему текущему состоянию. Таким образом, условие отвечает на вопрос «можно ли продолжить сейчас?», а событие запускает отдельную попытку изменить состояние другого процесса. [`CoordinationSession.evaluate/relatedMatches/outgoing/selectEvent`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

Фрагмент `evaluate`, который выбирает источник результата предиката:

```java
return predicate.relatedProcess() == null
        ? evaluator.evaluatePredicate(predicate, inputs.context()) : relatedMatches(predicate, object);
```

**Пример.** `approve` меняет состояние компании и разрешает следующую попытку `submit` заказа. `revise` меняет состояние компании и посылает `customer_changed`, которое само возвращает готовый заказ в `preparing`. [Сценарий 3-1-2](../../src/main/resources/seed/coordination-3-1-2.json) · [`CoordinationScenarioTest.waitsForApprovalAndDeliversTheChangeBeforeReturning`](../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java)

### 3.10. Состояние и последнее действие связанного процесса

**Зачем.** Одного состояния бывает мало. Два пути могут привести в одинаковое состояние, но только один подтверждает нужную операцию.

**Алгоритм.** `relatedMatches` разрешает именованную связь, требует непустой список, выбирает агрегатор `all` по `aggregate`, ищет снимок каждого адресата и сравнивает выбранное поле `state` или `last_action` строковым `=` либо `!=`. Пустая связь, отсутствующий процесс или `null` в проверяемом поле дают ложь. ДНФ может отдельно инвертировать итог агрегирования. `planStep` обновляет последнее действие только при успешном пользовательском переходе, а событие сохраняет его прежним. Запись замера сохраняет весь снимок. В 3-2 ветка `parameter` берёт актуальный замер и прогоняет его через обычный вычислитель в контексте фактического класса узла. [`RelatedProcess`, проверка поля и агрегатора](../../src/main/java/ru/moipis/workflow/condition/model/RelatedProcess.java) · [`CoordinationSession.relatedMatches/planStep`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

```java
String actual = "state".equals(related.field()) ? process.stateId() : process.lastActionId();
return actual != null && (predicate.operator().equals("=") == actual.equals(expected));
```

**Пример.** Для `submit` и `confirm` заказа проверяются сумма 1–100 000 включительно, `state = verified` и `last_action = approve` по `customer`. Тест `verifiedStateAloneIsInsufficient` создаёт ситуацию с нужным состоянием и неподходящим последним действием. В ТОР отдельный тест разрешает изменить изоляцию уже после испытания и показывает, что плохой текущий замер блокирует приёмку даже при сохранённых `ready` и `test_motor`. [ДНФ заказа](../../src/main/resources/seed/coordination-3-1-2.json) · [`CoordinationScenarioTest`](../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java) · [`TorScenarioTest.checksCurrentNodeValueEvenWhenLastActionIsASuccessfulTest`](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java)

### 3.11. Отправка и обработка событий

**Зачем.** Источник может уведомить один или несколько процессов через конфигурируемый маршрут. Каждый адресат применяет свои правила.

**Алгоритм.** `outgoing` для каждого элемента `emit` раскрывает `recipientLink`. Пустая связь даёт `EMPTY_RECIPIENT_LINK` до изменения состояния источника. Для каждого адресата создаётся сообщение с собственным ID и `parentId` текущего шага. После фиксации источника очередь передаёт сообщение в `process` как `EVENT`. У получателя проверяются запущенность и финальность процесса, затем `selectEvent` сверяет текущее состояние, имя события, членство отправителя в `sourceLink` и условие. Ноль подходящих дуг даёт отказ, несколько — ошибку. Неудачная попытка записывается отдельно, после неё сеанс продолжает доставку другим адресатам. [`EventEmission`](../../src/main/java/ru/moipis/workflow/template/model/EventEmission.java) · [`CoordinationSession.outgoing/process/selectEvent/deliverQueuedMessages`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

Фрагмент отбора событийной дуги в `selectEvent`:

```java
.filter(t -> t.from().equals(state.id()) && t.event().equals(event.event()))
.filter(t -> composition.targets(object, t.sourceLink()).contains(event.source()))
.filter(t -> evaluate(t.condition(), object, inputs).matches())
```

**Пример.** Если компания одобрена, `revise` переводит её в `checking` и уведомляет заказ. Если заказ ещё не запущен, доставка получит `PROCESS_NOT_STARTED`, а переход компании останется успешным. В ТОР `fault_bearing` может породить доставку `node_fault` агрегату через `owner`, после чего агрегат уведомит узлы. Для этих последних уведомлений родитель — запись доставки `node_fault`. [Проверка отказа доставки](../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java) · [Четвёртая строка журнала ТОР](../../src/main/resources/seed/tor-3-2-commands.json) · [Правила ТОР](../../src/main/resources/seed/tor-3-2.json)

### 3.12. Очереди и порядок исполнения

**Зачем.** Одно действие может породить цепочку из нескольких шагов. Порядок должен быть воспроизводимым, а следующая команда пользователя должна увидеть результат цепочки.

**Алгоритм в лабораторных.** Синхронизированная точка входа `CoordinationSession` выполняет исходную команду и до возврата опустошает общую `ArrayDeque`. `poll` берёт голову, `queue.addAll` добавляет потомков в хвост. Если исходный шаг создал A и B, а при доставке A появился C, порядок доставок будет A, B, C. Отказ по правилу становится записью и не останавливает цикл. При `IOException` записи доставки режим с подробным аудитом или DTO-командой очищает хвост и останавливает сеанс. Старый вход 3-1-2 сохраняет недоставленный хвост для обработки при следующей команде. Уже извлечённое сообщение в очередь повторно не кладётся. [`CoordinationSession.execute/deliverQueuedMessages/ensureRunning`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Тест FIFO после неоднозначной доставки](../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java) · [Тесты сбоев записи](../../src/test/java/ru/moipis/workflow/engine/CoordinationCommandTest.java)

```java
while ((message = queue.poll()) != null) {
    try {
        deliveries.add(process(new Step(message.id(), EVENT, message.recipient(), null, null, message, null)));
```

**Сравнение с файловым режимом.** Там у `DefaultStateMachine` свой `LinkedBlockingQueue<EventEnvelope>`. `send` возвращает `CompletableFuture`, `runWorker` в отдельном потоке забирает элементы. Этот путь обслуживает операции конкретного автомата. В учебном сеансе очередь хранит адресные доставки между объектами на время одной команды. На защите имеет смысл показать обе декларации очереди и объяснить их разные границы. [`DefaultStateMachine.send/runWorker`](../../src/main/java/ru/moipis/workflow/statemachine/DefaultStateMachine.java) · [`QueuedStateMachineTest`](../../src/test/java/ru/moipis/workflow/statemachine/QueuedStateMachineTest.java)

### 3.13. Изменение технических параметров

**Зачем.** Замер ниже или выше допуска бывает важным свидетельством дефекта. Движок должен сохранить факт и затем применить к нему правило допуска.

**Алгоритм.** Для `update_parameter` нужны `userId`, `objectId`, `parameterId` и ключ `value`. В HTTP ТОР `body.get("value")` различает отсутствующий ключ и явный JSON `null`. `planStep` требует запущенный незавершённый процесс. `planParameterChange` проверяет роль этапа, известность и тип параметра, затем `editParameters` этапа. `ParameterEditPolicy` поддерживает флаг или список ID. Сеанс планирует `before/after`, пишет запись и обновляет `values`. Состояние и последнее действие сохраняются. Допустимость измеренного числа по диапазону определяет предикат испытания или приёмки. [`TorWebController.submit`](../../src/main/java/ru/moipis/workflow/web/TorWebController.java) · [`CoordinationSession.planParameterChange/process`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [`ParameterValues.validate`](../../src/main/java/ru/moipis/workflow/engine/ParameterValues.java) · [`ParameterEditPolicy.allows/fromJson`](../../src/main/java/ru/moipis/workflow/template/model/ParameterEditPolicy.java)

```java
ParameterValues.validate(parameterId, value, parameters);
require(state.editParameters().allows(parameterId), "PARAMETER_NOT_EDITABLE");
var current = values.get(object.id());
return new CoordinationJournal.ParameterChange(parameterId, current.get(parameterId), value);
```

**Пример.** В четвёртом цикле `value: 6.4` для виброскорости ПУ-01 записывается как число. Виброконтроль при максимуме 4,5 мм/с отклоняется. После исправления до 2,1 мм/с испытание можно повторить. На уровне агрегата `sign` переводит из ТОиР в «Приёмку» без проверки готовности узлов. `accept` проверяет температуру агрегата, состояния, последние испытания и текущие замеры обоих узлов. При ложном условии агрегат остаётся в `inspection`. В примере задания 3-2 готовность узлов тоже проверяется при подписи проверяющего. [Команды строки 4](../../src/main/resources/seed/tor-3-2-commands.json) · [Переходы `sign` и `accept`](../../src/main/resources/seed/tor-3-2.json#L286) · [Пример в задании](../../../tasks/task_3-2.md#шаг-3-восстановленные-процессы-для-формы-32э) · [Тесты регистрации замеров](../../src/test/java/ru/moipis/workflow/engine/CoordinationCommandTest.java)

### 3.14. JSONL-логирование

**Зачем.** Из журнала должны быть видны ход процесса, причины остановок и связь между операцией и доставками. В ТОР из цепочки можно собрать сведения соответствующей строки бумажного журнала.

**Алгоритм.** `CoordinationSession.record` собирает `Entry` с UUID, временем, видом шага, объектом, состояниями, исходом и причиной, если она есть. Для события добавляются источник, адресат и `parentId`. Для замера указывается `parameterChange`. DTO-команды ТОР могут передать `metadata`, включая `journalRow` и даты работ. Роли автора берутся из каталога, а метка времени аудита — из `Instant.now()`. `CoordinationJournal.append` кодирует запись в UTF-8 и дописывает строку. При сбое записи он пытается восстановить прежнюю длину файла. Успешный шаг публикует изменения после возврата из `append`. `entries` читает журнал построчно, `text` отдаёт исходный текст для выгрузки. [`CoordinationSession.record/process`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [`CoordinationJournal.Entry/append/entries/text`](../../src/main/java/ru/moipis/workflow/engine/CoordinationJournal.java)

```java
var line = StandardCharsets.UTF_8.encode(mapper.writeValueAsString(entry) + "\n");
```

**Пример чтения следа.** В 3-1-2 найти `ACTION revise`, затем строку `EVENT customer_changed` с `parentId`, равным ID действия. В ТОР по `metadata.journalRow = 4` найти замер ПУ-01 и повторную приёмку НС-704. Доставки привязываются по цепочке `parentId`, даже если у самой строки события отсутствует `metadata.journalRow`. Паспорт при этом хранится в объекте, а вид работ, фактическая дата и описание дефекта передаются в метаданных. [Примеры журнала 3-1-2](report/md-format/report-3-1-2.md#5-журнал-выполнения) · [Примеры 3-2](report/md-format/report-3-2.md#4-проверки-и-демонстрация) · [`TorScenarioTest.reproducesFiveRowsAndLinksDeliveriesToTheirCommands`](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java)

## 4. Архитектурные решения

| Решение | Зачем оно подходит для работ | Альтернатива и цена |
| --- | --- | --- |
| Графы и предметные классы как данные | Механизм исполняет и Б.3, и проверку компании, и цикл ТОР. Граф можно открыть и сопоставить с диаграммой, а допуск поменять в конфигурации. | Java-код на каждый процесс даёт статические типы и удобный рефакторинг IDE, но привязывает изменения сценария к перекомпиляции. Строковые ссылки JSON требуют явной проверки при загрузке и тестов маршрутов. [`TemplateCatalogService.validateReferences`](../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java) · [Дуга приёмки ТОР](../../src/main/resources/seed/tor-3-2.json#L295) |
| Один сеанс и одна очередь для связанных процессов | При одной команде можно видеть согласованный порядок исходного шага и всех его доставок. Это соответствует последовательной модели задания 3-1-2. | Внешний брокер или параллельные workers требуют определить порядок, повторную доставку и обработку дублей. Цена одного сеанса — медленная цепочка блокирует следующие команды и чтения того же сеанса. [Условие задания 3-1-2](../../../tasks/task_3-1-2.md#события) · [`CoordinationSession.execute/deliverQueuedMessages`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) |
| Условия и события сосуществуют | Состояние и результат испытания можно проверить на момент приёмки. Событие сразу сообщает о дефекте и возвращает агрегат в обслуживание. | Только проверки потребовали бы отдельной команды для каждого возврата. Только уведомления потребовали бы хранить и синхронизировать копии готовности, а приёмке всё равно нужно учитывать текущий замер. [`relatedMatches` и `selectEvent`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Тест актуальности замера](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java) |
| Состав задаётся один раз | Из физического состава выводятся обе стороны навигации. Проверка при загрузке исключает расхождение владельца и узла. Это полезно, когда дефект должен найти владельца, а владелец должен проверить свои узлы. | При двух явных ссылках меньше инфраструктуры, но их требуется поддерживать согласованными. Строгий состав вводит правила кардинальности и отдельный индекс. [Отчёт, § 3](report/md-format/report-3-2.md#3-устройство-системы) · [`CompositionIndex`](../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java) |
| Тип значения и допуск проверяются на разных этапах | Правильное по типу число бывает признаком неисправности. Хранят действительный замер, а допуск оценивают через предикат на нужной дуге. | Запрет значений за пределами диапазона при записи упрощает состояние, но теряет фактическую картину дефекта. Два поля «сырое» и «принятое» потребовали бы правил их синхронизации. [`ParameterValues.validate`](../../src/main/java/ru/moipis/workflow/engine/ParameterValues.java) · [`DefaultConditionEvaluator.evaluatePredicate`](../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java) |
| Аудит до применения шага | Если запись шага не удалась, его состояние и замер ещё не опубликованы. Доставка имеет свою границу фиксации, поэтому можно отдельно указать, какие шаги цепочки состоялись. | Транзакция всей цепочки потребовала бы отложить публикацию всех изменений или добавить откат. Файл обеспечивает простую выгрузку, а частичный успех и сбои нескольких шагов нужно объяснять через отдельные записи. [`CoordinationSession.process`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Тесты сбоев аудита](../../src/test/java/ru/moipis/workflow/engine/CoordinationCommandTest.java) |
| Совместимые режимы вместо переноса всего в файловый движок | Отчёт объясняет выбор существующего координационного сеанса для ТОР. В текущем коде базовый вычислитель, каталог и модели общие, режимы отличаются входами, сохранением и исполнением. | Единый исполнитель мог бы убрать часть дублирования, но пришлось бы совместить жизненный цикл worker, файловые снимки, права и семантику доставки. [Обоснование в отчёте](report/md-format/report-3-2.md#3-устройство-системы) · [Файловый исполнитель](../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java) · [Загрузчик учебных режимов](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java) |

## 5. Паттерны проектирования

| Что реально применено | Участники, реализация и преимущество |
| --- | --- |
| **Type Object** | `ObjectClassDefinition` — описание предметного типа, `ConfiguredObject.classId` — ссылка на него, `CatalogService` — поиск и наследование. Благодаря этому `office_order` и насос можно описать данными с общим набором Java-моделей. [Объект](../../src/main/java/ru/moipis/workflow/engine/ConfiguredObject.java) · [Описание типа](../../src/main/java/ru/moipis/workflow/catalog/model/ObjectClassDefinition.java) · [`getEffectiveParameters`](../../src/main/java/ru/moipis/workflow/catalog/CatalogService.java) |
| **Табличный конечный автомат** | Состояния и дуги хранятся в `ProcessTemplate`. `CoordinationSession.selectAction/selectEvent` интерпретируют эти таблицы. В файловом режиме `DefaultStateMachine` индексирует дуги. Один алгоритм работает с несколькими графами, а выбор конкретной дуги можно проследить от JSON до журнала. Здесь уместен термин «табличный автомат». Сущности состояния хранят данные, делегирования поведения объектам состояний по GoF State в показанных путях нет. [Шаблон](../../src/main/java/ru/moipis/workflow/template/model/ProcessTemplate.java) · [Сеанс](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Автомат](../../src/main/java/ru/moipis/workflow/statemachine/DefaultStateMachine.java) |
| **Интерпретация правил в виде данных** | `DnfCondition`, `ConditionLiteral`, `PredicateDefinition` задают небольшую грамматику правил, `DefaultConditionEvaluator` и `CoordinationSession.evaluate` её исполняют. Это предметный интерпретатор в функциональном смысле. Методы интерпретации сосредоточены в вычислителе, а узлы выражения — записи с данными, без иерархии классов GoF Interpreter. Предметные проверки можно менять вместе с графом. [Модель ДНФ](../../src/main/java/ru/moipis/workflow/condition/model/DnfCondition.java) · [`evaluateDnf`](../../src/main/java/ru/moipis/workflow/condition/DefaultConditionEvaluator.java) |
| **Strategy для агрегации** | `Aggregation` — функциональный интерфейс. `AGGREGATIONS` сопоставляет имя алгоритму, `relatedMatches` выбирает алгоритм по `related.aggregate()`. Сейчас зарегистрирован только `all`. Для `any` надо добавить функцию и разрешить новое имя в конструкторе `RelatedProcess`. Алгоритм проверки отдельного объекта и код перехода при этом можно сохранить. [Реестр и вызов](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [Модель агрегатора](../../src/main/java/ru/moipis/workflow/condition/model/RelatedProcess.java) |
| **Входной адаптер и DTO** | `Task311ApiController` и `Task311DemoApplication` сводят HTTP и консоль к одной операции `Task311Commands.submit`. `Task311QueryAdapter.process` проектирует внутренний шаблон в `ProcessGraphDto`. `CoordinationSession.Command` — DTO команды ТОР. Вызов выполняет сеанс через диспетчеризацию по типу. Объект-операция с собственным `execute()`, как в GoF Command, здесь отсутствует. Преимущество — единые правила при разных входных форматах. [Контроллер](../../src/main/java/ru/moipis/workflow/web/Task311ApiController.java) · [Командный вход](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) · [Адаптер чтения](../../src/main/java/ru/moipis/workflow/web/Task311QueryAdapter.java) |
| **Фабрика и Repository в файловом режиме** | `StateMachineFactory` задаёт контракт создания, `DefaultStateMachineFactory.create` собирает автомат из шаблона и подключает вычислитель. `Repository` отделяет работу со снимком и фиксацию изменений от `FileRepository`. `DefaultWorkflowEngine` получает компоненты через конструктор, а `ObjectRuntime.commit` делегирует фиксацию движку. Выигрыш — вынесенная сборка автомата и сменяемая реализация хранения. [Фабрика](../../src/main/java/ru/moipis/workflow/statemachine/factory/DefaultStateMachineFactory.java) · [Интерфейс хранения](../../src/main/java/ru/moipis/workflow/repository/Repository.java) · [Движок](../../src/main/java/ru/moipis/workflow/engine/DefaultWorkflowEngine.java) |

Строгий состав из § 3.3 — правило предметной модели с индексом связей. Для GoF Composite требовался бы общий интерфейс операций для листа и группы с рекурсивным делегированием. Адресная доставка из § 3.11 также не реализует подписки Observer. Получатели вычисляются по `recipientLink` для конкретного перехода. [`CompositionIndex`](../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java) · [`CoordinationSession.outgoing`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)

## 6. Ограничения

- **Состояние и восстановление.** Каждый новый учебный сеанс начинает с готовых объектов без запущенных процессов. JSONL хранится после завершения, но загрузчик не воспроизводит его. В файловом режиме есть чтение сохранённого снимка и истории. Для восстановления именно учебного сеанса понадобятся явная схема снимка, правила обработки незавершённых доставок и стратегия повторных команд. [`CoordinationScenario.open`](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java) · [`CoordinationSession`, конструктор](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [`FileRepository.loadOrInitialize`](../../src/main/java/ru/moipis/workflow/repository/file/FileRepository.java)
- **Порядок доставки и зависание.** FIFO гарантирует порядок работы с уже поставленными сообщениями. У `deliverQueuedMessages` нет лимита глубины или числа шагов. Если конфигурация допускает бесконечную цепочку переотправок, команда займёт монитор сеанса. Проверка циклов физического состава защищает граф владения и сама по себе не проверяет граф событий. Возможное развитие — бюджет доставок на команду с понятным итогом и тесты на циклические маршруты. [`deliverQueuedMessages`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [`CompositionIndex`](../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java) · [Требование к демонстрационной цепочке](../../../tasks/task_3-1-2.md#события)
- **Гарантии аудита.** `FileChannel.write` с попыткой `truncate` помогает при ошибке записи строки. `append` не вызывает `force`, а мониторы сеанса действуют в рамках экземпляра приложения. Это ограничивает гарантии при падении системы и совместной записи из нескольких процессов. `entries` читает весь файл и разбирает каждую строку. Для больших журналов пригодились бы постраничное чтение и устойчивое хранилище с определённой границей фиксации. [`CoordinationJournal.append/entries`](../../src/main/java/ru/moipis/workflow/engine/CoordinationJournal.java) · [`CoordinationSession.view/snapshot`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)
- **Модель прав учебная.** На входе передаётся `userId`, по нему проверяются каталог и роли. В показанных контроллерах пользователь определяется из запроса. Для многопользовательской эксплуатации потребуется связывать ID с аутентифицированным субъектом. [`TorWebController.submit`](../../src/main/java/ru/moipis/workflow/web/TorWebController.java) · [`Task311Commands.submit`](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) · [`CoordinationSession.user`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java)
- **Границы конфигурации.** Один снимок процесса на объект, один собственный шаблон на класс, связи и состав закреплены при открытии, агрегатор только `all`. Метаданные проверяются как JSON-объект, а `metadataFields` описывает поля для UI. Сеанс не требует конкретный набор дат или формат каждой строки метаданных. Возможные расширения — валидация метаданных по схеме, несколько именованных процессов на объект и управляемое изменение состава. [`CoordinationSession.submit/planStep`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) · [`TemplateCatalogService.indexTemplates`](../../src/main/java/ru/moipis/workflow/template/TemplateCatalogService.java) · [`RelatedProcess`](../../src/main/java/ru/moipis/workflow/condition/model/RelatedProcess.java) · [`TorWebController.view`](../../src/main/java/ru/moipis/workflow/web/TorWebController.java)
- **Предметная модель ТОР учебная.** Температура корпуса и температура ступени сжатия сведены к одному параметру с пояснением `temperatureSource` в журнале. Это позволяет показать один механизм допуска для двух подвидов. Если понадобятся самостоятельные правила для этих измерений, их следует развести в схеме классов. [Образец журнала](../../../tasks/tor_samples/03_pumps_compressors_gost_54982.md) · [Отчёт, § 2](report/md-format/report-3-2.md#2-модель-процессов) · [Метаданные команд](../../src/main/resources/seed/tor-3-2-commands.json)

### Расхождения между документацией и кодом

| Что можно прочитать | Что проверять для защиты |
| --- | --- |
| Начало `architecture.md` описывает `DefaultWorkflowEngine`, worker и восстановление. | Это ранний файловый путь. В данном документе ниже есть раздел «Режимы исполнения», а привязка текущих точек входа видна в Maven. У трёх лабораторных в памяти `CoordinationSession` и аудит JSONL. [Архитектура](../architecture.md#режимы-исполнения) · [Профили](../../pom.xml) · [Загрузчик](../../src/main/java/ru/moipis/workflow/engine/CoordinationScenario.java) |
| В памятке о паттернах примеры `process` и `execute` показывают прежние сигнатуры и обход очереди прямо в `execute`. | Сейчас `process` рассчитывает `StepPlan`, а обход вынесен в `deliverQueuedMessages`. Порядок «запись, публикация, доставка» сохранён, но для показа кода лучше открыть текущие методы. [Прежние примеры](useful_info/architecture_patterns.md#3-внутрисеансовая-событийная-координация-in-session-event-driven-coordination) · [Текущий сеанс](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) |
| В задании 3-1-1 для пути по **составу** приведён `all`, истинный на пустом составе. | В выбранном варианте 3-1-1 используется наследование. Правило 3-1-2 для **связанных процессов** требует непустую связь, и `relatedMatches` явно проверяет это до `allMatch`. В ТОР для этого же механизма сохраняется правило 3-1-2. [Задание 3-1-1, § 2.2](../../../tasks/task_3-1-1.md#22-предикаты-и-условия) · [Задание 3-1-2](../../../tasks/task_3-1-2.md#условия-по-связанным-процессам) · [`relatedMatches`](../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java) |
| В примере задания 3-2 Форма 32Э разделяет проверку и разрешение на пуск. | Вариант проекта использует приложение Ц с двумя подписями. `sign` переводит в «Приёмку», `accept` одновременно подтверждает приёмку и возвращает в «В эксплуатации». Само задание требует учитывать подписи выбранного бланка. [Задание 3-2, пример и оговорка о подписях](../../../tasks/task_3-2.md#шаг-3-восстановленные-процессы-для-формы-32э) · [Бланк варианта 3](../../../tasks/tor_samples/03_pumps_compressors_gost_54982.md) · [Реальные дуги](../../src/main/resources/seed/tor-3-2.json#L286) |
| В отчёте ТОР есть цифры 419 и 423 теста, README ссылается на 423. | Это зафиксированные прогоны из отчёта. В `318f0b3` добавлены внешние HTTP-тесты ТОР, корневой Maven включает два модуля. Для ответа о числе тестов указывайте конкретную ревизию, команду и охват модулей. Для путеводителя сверены исходники тестов. [Отчёт, § 4](report/md-format/report-3-2.md#4-проверки-и-демонстрация) · [Корневой Maven](../../../pom.xml) · [`TorBlackBoxTest`](../../../integration-autotests/src/test/java/ru/moipis/workflow/autotests/TorBlackBoxTest.java) |
| Требование «каждая обработанная команда записывается» легко прочитать как обещание аудита каждого HTTP-запроса. | Граница аудита зависит от точки входа. В 3-1-1 `Task311Commands.submit` превращает даже неразбираемый JSON в запись об ошибке. В ТОР `TorWebController.submit` отвечает HTTP 400 на неразбираемый JSON или тело не в форме объекта до вызова сеанса. Отказы уже разобранных команд, например при недопустимом замере, попадают в JSONL. [Требование задания](../../../tasks/task_3-1-1.md#24-результаты-и-лог) · [`Task311Commands.submit`](../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java) · [`TorWebController.submit`](../../src/main/java/ru/moipis/workflow/web/TorWebController.java) |
| В `all_labs/README.md` ссылки на отчёты 3-1-1 и 3-1-2 ведут в прежний каталог `docs/report`. | Актуальные Markdown-отчёты находятся в `all_labs/docs/defense/report/md-format`. [README модуля](../../README.md) · [Отчёт 3-1-1](report/md-format/report-3-1-1.md) · [Отчёт 3-1-2](report/md-format/report-3-1-2.md) |

### Что показать преподавателю

| Работа | Короткий показ | Какие методы открыть |
| --- | --- | --- |
| 3-1-1 | Запустить `demo-office-valid`, провести состав и оплату, объяснить вторую группу ДНФ. На заказе с количеством 700 показать отказ на этапе согласования состава. Затем показать отличие ошибки `AMBIGUOUS_TRANSITION` от отказа по условию. [Сценарий защиты](task-3-1-1/plan.md) · [`Task311CommandsTest`](../../src/test/java/ru/moipis/workflow/engine/Task311CommandsTest.java) | `Task311Commands.submit → CoordinationSession.planStep → selectAction → DefaultConditionEvaluator.evaluateDnf`. |
| 3-1-2 | Запустить оба процесса, получить отказ `submit` до одобрения, повторить успешно, выполнить `revise`. В JSONL показать запись события по `parentId`. Отдельно разобрать, почему отказ доставки не отменяет переход компании. [Сценарий защиты](task-3-1-2/plan.md) · [`CoordinationScenarioTest`](../../src/test/java/ru/moipis/workflow/engine/CoordinationScenarioTest.java) | `relatedMatches`, `outgoing`, `selectEvent`, `deliverQueuedMessages`, `record` в `CoordinationSession`. |
| 3-2 | На НС-704 показать дефект или начало ТОиР, запись замера, испытания, `sign` и отказ или успех `accept`. Затем сравнить один и тот же замер 61 °C на насосе и компрессоре при готовых узлах. В аудите найти старое и новое значения. [План защиты](task-3-2/plan.md) · [`TorScenarioTest`](../../src/test/java/ru/moipis/workflow/engine/TorScenarioTest.java) · [`TorBlackBoxTest`](../../../integration-autotests/src/test/java/ru/moipis/workflow/autotests/TorBlackBoxTest.java) | Конструктор `CompositionIndex`, `TemplateCatalogService.templatesByClass`, `CoordinationSession.planParameterChange` и условия `accept` в конфигурации. |

Команды консольного запуска выполняются из `all_labs`. Для общего тестового прогона `mvn test` выполняется из корня репозитория. В Maven установлен `release=21`. Режим 3-1-1 читает по одной JSON-команде в строке, 3-1-2 — текстовые команды, а ТОР автоматически прогоняет подготовленный сценарий. [Инструкция в корневом README](../../../README.md#запуск) · [Профили и версия Java](../../pom.xml) · [Корневой Maven](../../../pom.xml)

```text
mvn -Ptask-3-1-1 compile exec:java
mvn -Pcoordination compile exec:java
mvn -Ptor compile exec:java
```
