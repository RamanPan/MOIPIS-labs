# Запуск консольных программ

Команды ниже выполняются из каталога `all_labs`. Нужны JDK 21+ и Maven 3.9+.

Каждый запуск — новый сеанс: прошлые процессы не подхватываются, журнал пишется в новый файл `journal.jsonl`.
Идентификатор в конце строки (`uuid`) каждый раз новый; сверяйте исход, состояния и причину.

Интерактивные программы 3.1.1 и 3.1.2 читают команды, пока открыт ввод. После последней команды нажмите Ctrl+D —
программа завершится, журнал уже записан.

## 3.1.1

Запуск:

```shell
cd all_labs
mvn -Ptask-3-1-1 compile exec:java
```

Первая строка — путь к журналу сеанса, например:

```text
Journal: .../all_labs/demo/task-3-1-1/run-…/journal.jsonl
```

Дальше вводите по одной JSON-команде на строку. Ответ печатается так:

```text
ИСХОД | состояние_до -> состояние_после | причина | uuid
```

`SUCCESS` и причина `null` — переход выполнен. `REJECTED` — команда отклонена, состояние не меняется, причина объясняет
отказ.

Сценарий заказа `demo-office-valid` (Б3-002, количество 120, предоплата 40%). Вводите строку и сверяйте ответ.

```text
{"type":"start","userId":"user_manager","objectId":"demo-office-valid"}
```

```text
SUCCESS | null -> registration | null | <uuid>
```

Менеджер Анна запускает процесс. До старта состояния нет, после старта заказ в «Регистрации».

```text
{"type":"action","userId":"user_manager","objectId":"demo-office-valid","actionId":"complete"}
```

```text
SUCCESS | registration -> composition_approval | null | <uuid>
```

Регистрация закрыта, заказ перешёл на согласование состава.

```text
{"type":"action","userId":"user_finance","objectId":"demo-office-valid","actionId":"approve"}
```

```text
REJECTED | composition_approval -> composition_approval | ACCESS_DENIED | <uuid>
```

Финансист Глеб не имеет роли этого этапа. Отказ записан, состояние то же.

```text
{"type":"action","userId":"user_manager","objectId":"demo-office-valid","actionId":"approve"}
```

```text
SUCCESS | composition_approval -> price_approval | null | <uuid>
```

Состав в допуске (не больше 500 единиц), заказ уходит на согласование цены.

```text
{"type":"action","userId":"user_procurement","objectId":"demo-office-valid","actionId":"correction"}
```

```text
SUCCESS | price_approval -> composition_approval | null | <uuid>
```

Специалист по закупкам Борис возвращает заказ на корректировку состава.

```text
{"type":"action","userId":"user_manager","objectId":"demo-office-valid","actionId":"approve"}
```

```text
SUCCESS | composition_approval -> price_approval | null | <uuid>
```

Состав согласован повторно.

```text
{"type":"action","userId":"user_procurement","objectId":"demo-office-valid","actionId":"approve"}
```

```text
SUCCESS | price_approval -> delivery_approval | null | <uuid>
```

Цена согласована, дальше график поставки.

```text
{"type":"action","userId":"user_logistics","objectId":"demo-office-valid","actionId":"approve"}
```

```text
SUCCESS | delivery_approval -> payment_approval | null | <uuid>
```

Логист Вера согласовала поставку, заказ на согласовании оплаты.

```text
{"type":"action","userId":"user_finance","objectId":"demo-office-valid","actionId":"approve"}
```

```text
SUCCESS | payment_approval -> execution_decision | null | <uuid>
```

Предоплата 40% проходит вторую группу условий офисного заказа (допуск до 50%). Глеб на своём этапе согласует оплату.

```text
{"type":"action","userId":"user_head","objectId":"demo-office-valid","actionId":"execute"}
```

```text
SUCCESS | execution_decision -> execution | null | <uuid>
```

Руководитель закупок Дарья отправляет заказ в выполнение.

```text
{"type":"action","userId":"user_executor","objectId":"demo-office-valid","actionId":"complete"}
```

```text
SUCCESS | execution -> completed | null | <uuid>
```

Исполнитель Егор завершает заказ. Это конечное состояние.

```text
{"type":"action","userId":"user_executor","objectId":"demo-office-valid","actionId":"complete"}
```

```text
REJECTED | completed -> completed | FINAL_STATE | <uuid>
```

Повторное действие в конечном состоянии отклоняется.

В том же сеансе можно показать заказ с количеством вне допуска, `demo-office-quantity-700` (Б3-003):

```text
{"type":"start","userId":"user_manager","objectId":"demo-office-quantity-700"}
```

```text
SUCCESS | null -> registration | null | <uuid>
```

```text
{"type":"action","userId":"user_manager","objectId":"demo-office-quantity-700","actionId":"complete"}
```

```text
SUCCESS | registration -> composition_approval | null | <uuid>
```

```text
{"type":"action","userId":"user_manager","objectId":"demo-office-quantity-700","actionId":"approve"}
```

```text
REJECTED | composition_approval -> composition_approval | CONDITION_NOT_MET | <uuid>
```

У `office_order` максимум 500 единиц, в заказе 700. Согласование состава не проходит, заказ остаётся на том же этапе.

## 3.1.2

Запуск:

```shell
cd all_labs
mvn -Pcoordination compile exec:java
```

Первая строка:

```text
Journal: .../all_labs/demo/coordination/run-…/journal.jsonl
```

Команды текстовые, по одной на строку: `start <пользователь> <объект>` или `action <пользователь> <объект> <действие>`.
Пустая строка пропускается. Ответ:

```text
ВИД объект операция | состояние_до -> состояние_после | ИСХОД | id=<uuid>
```

У отказа в той же строке добавляется `reason=…`. Событие, порождённое командой, печатается следующей строкой и ссылается
на команду через `parentId`.

Основной сценарий. Заказ `order-1` и проверка заказчика `company-1`.

```text
start manager order-1
```

```text
START order-1 manager | null -> preparing | SUCCESS | id=<uuid>
```

Менеджер запускает заказ, он в подготовке.

```text
start reviewer company-1
```

```text
START company-1 reviewer | null -> checking | SUCCESS | id=<uuid>
```

Проверяющий запускает процесс заказчика, он на проверке.

```text
action manager order-1 submit
```

```text
ACTION order-1 manager submit | preparing -> preparing | REJECTED reason=CONDITION_NOT_MET | id=<uuid>
```

Сдать заказ нельзя: заказчик ещё не одобрен. Состояние заказа не меняется.

```text
action reviewer company-1 approve
```

```text
ACTION company-1 reviewer approve | checking -> verified | SUCCESS | id=<uuid>
```

Проверяющий одобряет заказчика.

```text
action manager order-1 submit
```

```text
ACTION order-1 manager submit | preparing -> ready | SUCCESS | id=<uuid>
```

Повторная сдача проходит, заказ готов к подтверждению.

```text
action reviewer company-1 revise
```

Две строки. Сначала исходная команда, затем доставленное событие:

```text
ACTION company-1 reviewer revise | verified -> checking | SUCCESS | id=<uuid-команды>
EVENT order-1 customer_changed source=company-1 parentId=<uuid-команды> | ready -> preparing | SUCCESS | id=<uuid-события>
```

Повторная проверка возвращает заказчика в `checking` и порождает событие `customer_changed`. Оно возвращает готовый
заказ в подготовку. `parentId` события совпадает с `id` команды `revise`.

```text
action reviewer company-1 approve
```

```text
ACTION company-1 reviewer approve | checking -> verified | SUCCESS | id=<uuid>
```

Заказчик снова одобрен.

```text
action manager order-1 submit
```

```text
ACTION order-1 manager submit | preparing -> ready | SUCCESS | id=<uuid>
```

Заказ снова готов к подтверждению.

```text
action manager order-1 confirm
```

```text
ACTION order-1 manager confirm | ready -> done | SUCCESS | id=<uuid>
```

Подтверждение переводит заказ в конечное состояние `done`.

Отказ доставки смотрите в новом запуске той же команды `mvn`. Заказ не стартуют:

```text
start reviewer company-1
```

```text
START company-1 reviewer | null -> checking | SUCCESS | id=<uuid>
```

```text
action reviewer company-1 approve
```

```text
ACTION company-1 reviewer approve | checking -> verified | SUCCESS | id=<uuid>
```

```text
action reviewer company-1 revise
```

```text
ACTION company-1 reviewer revise | verified -> checking | SUCCESS | id=<uuid-команды>
EVENT order-1 customer_changed source=company-1 parentId=<uuid-команды> | null -> null | REJECTED reason=PROCESS_NOT_STARTED | id=<uuid-события>
```

Переход источника выполняется. Доставка события незапущенному заказу отклоняется отдельно и не откатывает проверку
заказчика.

## 3.2

Консольная программа не ждёт ввода. Она сама проигрывает сценарий пяти строк журнала ТОиР из
`all_labs/src/main/resources/seed/tor-3-2-commands.json` и сверяет каждый результат с ожидаемым.

Запуск:

```shell
cd all_labs
mvn -Ptor compile exec:java
```

Ожидаемый вывод — ровно две строки:

```text
Journal: .../all_labs/demo/tor/run-…/journal.jsonl
Audit entries: 75
```

Первая строка — путь к JSONL-журналу этого прогона. Вторая — число записей аудита: команды сценария плюс доставленные
события между агрегатом и его узлами. Процесс завершается с кодом 0.

В журнале пять успешных приёмок (Егоров принимает узел обратно в эксплуатацию): НС-704, КМ-319, НС-812, снова НС-704,
КМ-319. Три отказа `CONDITION_NOT_MET` сценарий ожидает и они не ломают прогон:

- испытание ЭД-55, пока изоляция 2,1 МОм ниже допуска;
- испытание подшипника ПУ-01 при вибрации 6,4 мм/с;
- приёмка насоса НС-704 при температуре корпуса 64 °C (для насоса это выше допуска, для компрессора 64 °C допустимы).

После каждого такого отказа сценарий записывает исправленное измерение и доводит цикл до приёмки. Если какая-то команда
даст не тот исход, программа завершится с ошибкой `Unexpected result` и код выхода будет ненулевым — двух строк выше
тогда не будет.
