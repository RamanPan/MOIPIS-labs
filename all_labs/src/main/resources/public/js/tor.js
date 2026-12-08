import { parseJson, stringifyJson } from './api.js';
import { parameterValue } from './parameter-input.js';

const byId = id => document.getElementById(id);
const user = byId('user');
const operation = byId('operation');
const form = byId('command');
const fields = byId('fields');
const send = byId('send');
const refresh = byId('refresh');
const outcomes = { SUCCESS: 'Успех', REJECTED: 'Отказ', ERROR: 'Ошибка' };
const reasons = {
  ACCESS_DENIED: 'У пользователя нет права выполнить операцию.',
  CONDITION_NOT_MET: 'Условия перехода не выполнены.',
  PROCESS_NOT_STARTED: 'Сначала запустите процесс.',
  INVALID_PARAMETER_TYPE: 'Проверьте тип замера.',
  INVALID_ACTION: 'Операция недоступна на текущем этапе.'
};

let data;
let selected;
let target;
let busy = false;
let uncertain = false;

function tag(name, text) {
  const element = document.createElement(name);
  if (text !== undefined) element.textContent = text;
  return element;
}

function status(message, error = false) {
  byId('status').textContent = message;
  byId('status').dataset.error = String(error);
}

function options(select, choices) {
  const value = select.value;
  select.replaceChildren(...choices.map(([id, label]) => new Option(label, id)));
  if (choices.some(([id]) => id === value)) select.value = value;
}

function object(id) {
  return data.objects.find(item => item.id === id);
}

const nodes = item => Object.entries(item.composition)
  .filter(([name]) => name !== 'owner').flatMap(([, ids]) => ids);

function equipment() {
  const term = byId('search').value.toLowerCase();
  const classId = byId('class-filter').value;
  const stateId = byId('state-filter').value;
  const matches = data.objects.filter(item => !item.composition.owner
    && (!classId || item.classId === classId)
    && (!stateId || (item.process?.stateId ?? 'idle') === stateId)
    && [item.id, item.values.brand].some(value => String(value ?? '').toLowerCase().includes(term)));
  byId('equipment').replaceChildren(...matches.map(item => {
    const button = tag('button', item.id + ' · ' + (item.values.brand ?? item.classId));
    button.type = 'button';
    button.setAttribute('aria-pressed', item.id === selected);
    button.addEventListener('click', () => {
      selected = target = item.id;
      equipment();
      card();
    });
    return button;
  }));
  if (!matches.length) byId('equipment').textContent = 'Совпадений нет.';
}

function card() {
  const root = object(selected);
  const item = object(target);
  const container = byId('object');
  if (!root || !item) return;
  const select = tag('select');
  select.id = 'target';
  options(select, [root.id, ...nodes(root)].map(id => {
    const member = object(id);
    return [id, id + ' · ' + data.classes.find(type => type.id === member.classId).title
      + ' · ' + (member.state?.title ?? 'Процесс не запущен')];
  }));
  select.value = target;
  select.addEventListener('change', () => {
    target = select.value;
    card();
    byId('target').focus();
  });
  const label = tag('label', 'Агрегат или узел');
  label.append(select);
  const summary = tag('dl');
  const last = data.actions.find(action => action.id === item.process?.lastActionId);
  summary.append(tag('dt', 'Этап'), tag('dd', item.state?.title ?? 'Процесс не запущен'),
    tag('dt', 'Последнее действие'), tag('dd', last?.title ?? '—'));
  Object.values(item.parameters).forEach(definition => {
    summary.append(tag('dt', definition.title), tag('dd', item.values[definition.id] ?? '—'));
  });
  const members = tag('ul');
  for (const id of nodes(root)) {
    const member = object(id);
    const measurements = Object.values(member.parameters)
      .map(parameter => parameter.title + ' — ' + (member.values[parameter.id] ?? '—'));
    members.append(tag('li', [id, member.state?.title ?? 'Процесс не запущен', ...measurements].join(' · ')));
  }
  container.replaceChildren(label, summary);
  if (members.childElementCount) container.append(tag('h3', 'Состав'), members);
  const choices = [
    ...(item.canStart ? [['start', 'Запустить процесс']] : []),
    ...item.actions.map(action => ['action:' + action.id, action.title]),
    ...item.editableParameters.map(id => ['update_parameter:' + id, 'Записать замер · ' + item.parameters[id].title])
  ];
  options(operation, choices);
  form.hidden = choices.length === 0;
  renderFields();
}

function input(name, title, type) {
  const label = tag('label', title);
  const control = tag('input');
  control.type = type;
  control.name = name;
  label.append(control);
  fields.append(label);
  return control;
}

function renderFields() {
  fields.replaceChildren();
  const [type, id] = operation.value.split(':');
  if (type === 'update_parameter') {
    const item = object(target);
    const definition = item.parameters[id];
    const control = input('value', definition.title, 'text');
    control.required = true;
    if (definition.type !== 'string') control.inputMode = 'decimal';
    control.value = item.values[id] ?? '';
    if (definition.min != null || definition.max != null) {
      const limits = [definition.min == null ? '' : '≥ ' + definition.min,
        definition.max == null ? '' : '≤ ' + definition.max].filter(Boolean).join(' и ');
      control.parentElement.append(tag('small', 'Учебный допуск ' + limits));
    }
  }
  for (const field of data.metadataFields) {
    if (field.actions.length === 0 || (type === 'action' && field.actions.includes(id))) {
      const control = input('meta-' + field.id, field.title, field.type === 'integer' ? 'number' : field.type);
      if (field.type === 'integer') control.min = '1';
    }
  }
}

function journal() {
  const filter = byId('journal-object').value;
  const ids = filter ? [filter, ...nodes(object(filter))] : [];
  const row = byId('journal-row').value;
  const outcome = byId('journal-outcome').value;
  const rowByEntry = new Map(data.journal.map(entry => [entry.id, entry.metadata?.journalRow]));
  for (const entry of data.journal) {
    if (entry.parentId) rowByEntry.set(entry.id, rowByEntry.get(entry.parentId));
  }
  const matches = data.journal.filter(entry => (!filter || ids.includes(entry.objectId))
    && (!row || String(rowByEntry.get(entry.id)) === row) && (!outcome || entry.outcome === outcome));
  const rendered = matches.slice().reverse().map(entry => journalEntry(entry, rowByEntry));
  const shown = new Set(matches.map(entry => entry.id));
  const related = new Set();
  const entries = new Map(data.journal.map(entry => [entry.id, entry]));
  for (const entry of matches) {
    for (let parent = entry.parentId; parent && !shown.has(parent) && !related.has(parent);
      parent = entries.get(parent)?.parentId) {
      related.add(parent);
    }
  }
  for (const entry of data.journal) {
    if (related.has(entry.id)) rendered.push(journalEntry(entry, rowByEntry));
  }
  byId('journal').replaceChildren(...(rendered.length ? rendered : [tag('li', 'Записей пока нет.')]));
}

function journalEntry(entry, rowByEntry) {
  const item = tag('li');
  item.id = 'entry-' + entry.id;
  item.tabIndex = -1;
  const rowId = rowByEntry.get(entry.id);
  const title = data.actions.find(action => action.id === entry.actionId)?.title
    ?? ({ START: 'Запуск', UPDATE_PARAMETER: 'Замер', EVENT: entry.eventName })[entry.kind];
  item.append(tag('strong', [entry.objectId, title, outcomes[entry.outcome], rowId && 'строка ' + rowId]
    .filter(Boolean).join(' · ')));
  item.append(tag('p', (entry.before ?? '—') + ' → ' + (entry.after ?? '—')));
  if (entry.userId) {
    const author = data.users.find(candidate => candidate.id === entry.userId);
    const titles = (entry.roles ?? []).map(id => data.roles.find(role => role.id === id)?.title ?? id);
    item.append(tag('p', [author?.name ?? entry.userId, ...titles].join(' · ')));
  }
  if (entry.parameterChange) {
    const change = entry.parameterChange;
    const label = object(entry.objectId)?.parameters[change.parameterId]?.title ?? change.parameterId;
    item.append(tag('p', label + ' · ' + (change.before ?? '—') + ' → ' + (change.after ?? '—')));
  }
  if (entry.metadata) {
    for (const [key, value] of Object.entries(entry.metadata)) {
      const field = data.metadataFields.find(candidate => candidate.id === key);
      item.append(tag('p', (field?.title ?? key) + ' · ' + (value == null ? '—' :
        typeof value === 'object' ? stringifyJson(value) : value)));
    }
  }
  if (entry.reason) item.append(tag('p', entry.explanation ?? reasons[entry.reason] ?? entry.reason));
  if (entry.parentId) {
    const link = tag('a', 'Исходная операция');
    link.href = '#entry-' + entry.parentId;
    item.append(tag('p', entry.sourceId + ' → ' + entry.recipientId + ' · '), link);
  }
  return item;
}

async function load() {
  const response = await fetch('/api/tor' + (user.value ? '?userId=' + encodeURIComponent(user.value) : ''),
    { cache: 'no-store' });
  if (!response.ok) throw new Error('Не удалось загрузить сеанс.');
  data = parseJson(await response.text());
}

async function reload() {
  await load();
  const roots = data.objects.filter(item => !item.composition.owner);
  const firstLoad = !user.options.length;
  options(user, data.users.map(entry => [entry.id, entry.name + ' · ' + entry.roles.map(id =>
    data.roles.find(role => role.id === id)?.title ?? id).join(', ')]));
  if (firstLoad && user.value) await load();
  selected ??= roots[0]?.id;
  target ??= selected;
  options(byId('class-filter'), [['', 'Все'], ...data.classes
    .filter(type => roots.some(item => item.classId === type.id)).map(type => [type.id, type.title])]);
  const states = new Map(data.objects.filter(item => item.state).map(item => [item.state.id, item.state.title]));
  options(byId('state-filter'), [['', 'Все'], ['idle', 'Процесс не запущен'], ...states]);
  options(byId('journal-object'), [['', 'Всё оборудование'], ...roots.map(item => [item.id, item.id])]);
  equipment();
  card();
  journal();
}

function lock(value) {
  busy = value;
  refresh.disabled = value;
  user.disabled = value;
  send.disabled = value || uncertain;
  operation.disabled = value;
  fields.querySelectorAll('input').forEach(control => { control.disabled = value; });
  byId('target')?.toggleAttribute('disabled', value);
  byId('equipment').querySelectorAll('button').forEach(button => { button.disabled = value; });
}

async function refreshView() {
  lock(true);
  status('Загрузка…');
  try {
    await reload();
    uncertain = false;
    status('');
  } catch (error) {
    uncertain = true;
    status(error.message, true);
  } finally {
    lock(false);
  }
}

form.addEventListener('submit', async event => {
  event.preventDefault();
  if (busy || uncertain) return;
  const [type, id] = operation.value.split(':');
  const command = { type, userId: user.value, objectId: target, metadata: {} };
  try {
    if (type === 'action') command.actionId = id;
    if (type === 'update_parameter') {
      command.parameterId = id;
      command.value = parameterValue(object(target).parameters[id].type, form.elements.value.value);
    }
    for (const field of data.metadataFields) {
      const control = form.elements['meta-' + field.id];
      if (control?.value) command.metadata[field.id] = field.type === 'integer'
        ? parameterValue('integer', control.value) : control.value;
    }
  } catch (error) {
    status(error.message, true);
    return;
  }
  lock(true);
  status('Отправка…');
  try {
    const response = await fetch('/api/tor/commands', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: stringifyJson(command)
    });
    const result = parseJson(await response.text());
    if (!result.command && response.status >= 500) throw new Error();
    let message = result.command?.explanation ?? reasons[result.command?.reason]
      ?? result.command?.reason ?? result.message ?? 'Операция выполнена.';
    const failedDeliveries = (result.deliveries ?? []).filter(entry => entry.outcome !== 'SUCCESS');
    if (response.ok) {
      await reload();
      if (failedDeliveries.length) {
        const failures = failedDeliveries.map(entry =>
          entry.recipientId + ' · ' + (entry.explanation ?? reasons[entry.reason] ?? entry.reason));
        message = 'Команда выполнена. Доставка отклонена. ' + failures.join(' ');
      }
    } else {
      await load();
      journal();
    }
    status(message, !response.ok || failedDeliveries.length > 0);
  } catch {
    uncertain = true;
    status('Ответ не подтверждён. Операция могла сохраниться. Обновите данные.', true);
  } finally {
    lock(false);
  }
});

refresh.addEventListener('click', refreshView);
user.addEventListener('change', refreshView);
operation.addEventListener('change', renderFields);
for (const id of ['search', 'class-filter', 'state-filter']) {
  byId(id).addEventListener('input', () => { if (data) { equipment(); lock(busy); } });
}
for (const id of ['journal-object', 'journal-row', 'journal-outcome']) {
  byId(id).addEventListener('input', () => { if (data) journal(); });
}
refreshView();
