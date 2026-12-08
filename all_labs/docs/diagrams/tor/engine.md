# Классы исполнения

```mermaid
classDiagram
    CoordinationScenario --> CatalogService : эффективные параметры
    CoordinationScenario --> TemplateCatalogService : шаблоны
    CoordinationScenario --> CompositionIndex : проверка состава
    CoordinationScenario --> CoordinationSession : открывает
    CoordinationSession --> CompositionIndex : ищет связи
    CoordinationSession --> DefaultConditionEvaluator : проверяет предикаты
    CoordinationSession --> CoordinationJournal : фиксирует шаги
    CoordinationSession *-- ProcessSnapshot : этап и last_action
    CoordinationSession ..> Command : принимает
    CoordinationSession ..> Result : возвращает
    TorDemoApplication --> CoordinationSession
    TorWebController --> CoordinationSession
    class CoordinationSession {
      submit(Command) Result
      view(userId) View
    }
    class CoordinationJournal {
      append(Entry)
      entries() List
    }
    class CompositionIndex {
      targets(object, link) List
    }
```
