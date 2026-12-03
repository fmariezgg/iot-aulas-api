import { api, fetchAll } from '../api.js';
import { h, table, pager, formModal, field, select, toast, toastError, refresh, num, orNull, badge, fmtDate, fmtNum, requireActor, STATUS_COLOR } from '../ui.js';
import { SEVERITY, OPERATORS, OPERATOR_SYMBOL, label } from '../i18n.js';

let page = 0;
let tab = 'alerts';
let onlyOpen = true;

export async function render() {
  const tabs = h('div', { class: 'tabs' },
    h('button', { class: tab === 'alerts' ? 'active' : '', onclick: () => { tab = 'alerts'; refresh(); } }, 'Alertas'),
    h('button', { class: tab === 'rules' ? 'active' : '', onclick: () => { tab = 'rules'; page = 0; refresh(); } }, 'Reglas'));
  return h('div', {}, tabs, tab === 'alerts' ? await alertsTab() : await rulesTab());
}

async function alertsTab() {
  const res = await api.get('/alerts', { page, size: 10, open: onlyOpen ? true : '' });
  const act = (a, verb, done) => {
    const actor = requireActor();
    if (!actor) return;
    api.patch(`/alerts/${a.id}/${verb}`, { userId: actor }).then(() => { toast(done); refresh(); }).catch(toastError);
  };
  const chk = h('input', { type: 'checkbox', checked: onlyOpen ? true : undefined });
  chk.addEventListener('change', () => { onlyOpen = chk.checked; page = 0; refresh(); });
  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Alertas'), h('label', { class: 'toolbar' }, chk, 'Solo abiertas')),
    h('div', { class: 'card' },
      table([
        { title: 'Severidad', render: (a) => badge(label(SEVERITY, a.severity), STATUS_COLOR[a.severity]) },
        { title: 'Alerta', render: (a) => h('div', {}, h('b', {}, a.ruleName),
          h('div', { class: 'muted small' }, `${a.metric} ${OPERATOR_SYMBOL[a.operator]} ${fmtNum(a.threshold)} · valor observado ${fmtNum(a.observedValue)}`)) },
        { title: 'Dispositivo', render: (a) => a.deviceName },
        { title: 'Disparada', render: (a) => fmtDate(a.triggeredAt), class: 'nowrap' },
        { title: 'Estado', render: (a) => a.resolvedAt ? badge('Resuelta', 'green') : a.acknowledgedAt ? badge(`Reconocida por ${a.acknowledgedByName}`, 'blue') : badge('Abierta', 'red') },
        { title: '', class: 'actions', render: (a) => h('span', {},
          !a.acknowledgedAt && !a.resolvedAt ? h('button', { class: 'btn sm', onclick: () => act(a, 'acknowledge', 'Alerta reconocida') }, 'Reconocer') : null,
          !a.resolvedAt ? h('button', { class: 'btn sm', onclick: () => act(a, 'resolve', 'Alerta resuelta') }, 'Resolver') : null) },
      ], res.content, onlyOpen ? 'No hay alertas abiertas 🎉' : 'No hay alertas'),
      pager(res, page, (p) => { page = p; refresh(); })));
}

async function rulesTab() {
  const [res, metrics, devices] = await Promise.all([api.get('/alert-rules', { page, size: 10 }), api.get('/metric-types'), fetchAll('/devices')]);
  const openForm = () => {
    const actor = requireActor();
    if (!actor) return;
    formModal({
      title: 'Nueva regla de alerta',
      build: () => [
        field('Nombre', h('input', { name: 'name', maxlength: 100, required: true, placeholder: 'Temperatura alta' }), null, true),
        field('Métrica', select('metric', metrics.map((m) => [m.code, `${m.displayName} (${m.unit ?? ''})`]), 'temperature'), null, true),
        field('Dispositivo', select('deviceId', devices.map((d) => [d.id, d.name]), '', 'Todos los dispositivos'), 'opcional'),
        h('div', { class: 'grid cols-2' },
          field('Condición', select('operator', Object.entries(OPERATORS), 'GT'), null, true),
          field('Umbral', h('input', { name: 'threshold', type: 'number', step: 'any', required: true }), null, true)),
        field('Severidad', select('severity', Object.entries(SEVERITY), 'MEDIUM')),
      ],
      onSubmit: async (d) => {
        await api.post('/alert-rules', { name: d.name.trim(), metric: d.metric, deviceId: num(orNull(d.deviceId)), operator: d.operator,
          threshold: Number(d.threshold), severity: d.severity, createdBy: actor });
        toast('Regla creada'); refresh();
      },
    });
  };
  const toggle = (r) => api.patch(`/alert-rules/${r.id}/active`, { active: !r.active })
    .then(() => { toast(r.active ? 'Regla desactivada' : 'Regla activada'); refresh(); }).catch(toastError);
  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Reglas de alerta'), h('button', { class: 'btn primary', onclick: openForm }, '+ Nueva regla')),
    h('div', { class: 'card' },
      table([
        { title: 'Regla', render: (r) => h('b', {}, r.name) },
        { title: 'Condición', render: (r) => `${r.metric} ${OPERATOR_SYMBOL[r.operator]} ${fmtNum(r.threshold)}` },
        { title: 'Aplica a', render: (r) => r.deviceName ?? 'Todos los dispositivos' },
        { title: 'Severidad', render: (r) => badge(label(SEVERITY, r.severity), STATUS_COLOR[r.severity]) },
        { title: 'Estado', render: (r) => badge(r.active ? 'Activa' : 'Inactiva', r.active ? 'green' : 'gray') },
        { title: '', class: 'actions', render: (r) => h('button', { class: 'btn sm', onclick: () => toggle(r) }, r.active ? 'Desactivar' : 'Activar') },
      ], res.content, 'Aún no hay reglas'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
