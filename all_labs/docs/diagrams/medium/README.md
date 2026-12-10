# Диаграммы 3-1-1, 3-1-2 и 3-2 средней детализации

Схемы показывают сценарии работы пользователя, состояния процессов и устройство системы. Готовые SVG можно открыть в браузере. Исходники PlantUML доступны рядом.

## 3-1-1. Исполнение процесса Б.3

[Текст для выступления по трём диаграммам](task-3-1-1/README.md).

| Схема | Для чего показать | Файлы |
| --- | --- | --- |
| Взаимодействие с системой | Выбрать готовый заказ, провести его через согласование и выполнение, просмотреть отказы и выгрузить журнал. | [SVG](task-3-1-1/rendered/business-sequence.svg) · [PlantUML](task-3-1-1/business-sequence.puml) |
| Классы исполнителя | Различить готовый объект, шаблон по классу и снимок по ID заказа. Показать, где проверяются роли, условия и журналирование. | [SVG](task-3-1-1/rendered/classes.svg) · [PlantUML](task-3-1-1/classes.puml) |
| Состояния заказа Б.3 | Проследить основной маршрут, возвраты, отложения, роли этапов и условия G1–G5. | [SVG](task-3-1-1/rendered/states.svg) · [PlantUML](task-3-1-1/states.puml) |
| Обработка команды | Проследить запуск или действие от запроса до записи в журнал и смены этапа заказа. | [SVG](task-3-1-1/rendered/command.svg) · [PlantUML](task-3-1-1/command.puml) |

Код для сверки — [конфигурация Б.3](../../../src/main/resources/seed/task-3-1-1.json), [Task311Commands.submit](../../../src/main/java/ru/moipis/workflow/engine/Task311Commands.java#L56), [CoordinationSession.process](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L232).

## 3-1-2. Взаимодействие заказа и заказчика

[Текст для выступления по четырём диаграммам](task-3-1-2/README.md).

| Схема | Для чего показать | Файлы |
| --- | --- | --- |
| Взаимодействие с системой | Подготовить и подтвердить заказ, одобрить заказчика, назначить повторную проверку и проследить её влияние на заказ. | [SVG](task-3-1-2/rendered/business-sequence.svg) · [PlantUML](task-3-1-2/business-sequence.puml) |
| Классы координации | Связать `RelatedProcess`, снимки, определения отправки и приёма события с очередью и журналом. | [SVG](task-3-1-2/rendered/classes.svg) · [PlantUML](task-3-1-2/classes.puml) |
| Состояния заказа | Объяснить общий guard для `submit` и `confirm`, затем две причины возврата из `ready`: действие и событие. | [SVG](task-3-1-2/rendered/order-states.svg) · [PlantUML](task-3-1-2/order-states.puml) |
| Состояния проверки заказчика | Показать, как `approve` выполняет часть условия заказа, а `revise` отправляет событие адресатам из `orders`. | [SVG](task-3-1-2/rendered/company-states.svg) · [PlantUML](task-3-1-2/company-states.puml) |
| Доставка события | Различить отказ исходной команды и отказ доставки, показать порядок записей `ACTION` и `EVENT`. | [SVG](task-3-1-2/rendered/event-delivery.svg) · [PlantUML](task-3-1-2/event-delivery.puml) |

Код для сверки — [конфигурация 3-1-2](../../../src/main/resources/seed/coordination-3-1-2.json), [CoordinationSession.relatedMatches](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L379), [CoordinationSession.execute](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java#L196).

## 3-2. Техническое обслуживание и ремонт (ТОиР)

[Текст для выступления по диаграммам ТОиР](tor/README.md).

| Схема | Для чего показать | Файлы |
| --- | --- | --- |
| Взаимодействие с системой | Выбрать оборудование, начать ТОиР, зафиксировать дефект и замеры, провести испытания и приёмку. | [SVG](tor/rendered/business-sequence.svg) · [PlantUML](tor/business-sequence.puml) |
| Состав агрегата СУГ | Показать наследование паспорта и шаблона, состав агрегата и допуски измерений. | [SVG](tor/rendered/composition.svg) · [PlantUML](tor/composition.puml) |
| Обмен событиями | Проследить, как дефект узла открывает ТОиР и запускает ревизию обоих узлов. | [SVG](tor/rendered/events.svg) · [PlantUML](tor/events.puml) |
| Доставка событий при дефекте двигателя | Проследить выполнение команды, переходы по событиям и связанные записи журнала. | [SVG](tor/rendered/event-delivery.svg) · [PlantUML](tor/event-delivery.puml) |
| Состояния агрегата | Показать этапы ТОиР, роли и условия возврата в эксплуатацию. | [SVG](tor/rendered/aggregate.svg) · [PlantUML](tor/aggregate.puml) |
| Состояния электродвигателя | Проследить ремонт, ввод замера изоляции и испытание. | [SVG](tor/rendered/motor.svg) · [PlantUML](tor/motor.puml) |
| Состояния подшипникового узла | Проследить ремонт, ввод замера виброскорости и виброконтроль. | [SVG](tor/rendered/bearing.svg) · [PlantUML](tor/bearing.puml) |
| Классы исполнения | Связать команды, проверку условий, снимки, замеры, события и журнал. | [SVG](tor/rendered/engine.svg) · [PlantUML](tor/engine.puml) |

Код для сверки — [конфигурация ТОиР](../../../src/main/resources/seed/tor-3-2.json), [состав оборудования](../../../src/main/java/ru/moipis/workflow/engine/CompositionIndex.java), [сеанс исполнения](../../../src/main/java/ru/moipis/workflow/engine/CoordinationSession.java).

## Повторная генерация SVG

Команды для PowerShell из папки `all_labs`, если JAR PlantUML находится в `.tools`.

```powershell
java '-Djava.awt.headless=true' -jar .tools/plantuml-1.2025.2.jar -charset UTF-8 -failfast2 -tsvg -o rendered 'docs/diagrams/medium/task-3-1-1/*.puml'
java '-Djava.awt.headless=true' -jar .tools/plantuml-1.2025.2.jar -charset UTF-8 -failfast2 -tsvg -o rendered 'docs/diagrams/medium/task-3-1-2/*.puml'
java '-Djava.awt.headless=true' -jar .tools/plantuml-1.2025.2.jar -charset UTF-8 -failfast2 -tsvg -o rendered 'docs/diagrams/medium/tor/*.puml'
```
