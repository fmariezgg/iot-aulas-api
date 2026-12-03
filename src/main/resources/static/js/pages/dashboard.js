import { api } from '../api.js';
import { h, badge, fmtDate, ago, table, empty, STATUS_COLOR } from '../ui.js';
import { DEVICE_STATUS, SEVERITY } from '../i18n.js';

const COLORS = { ONLINE: '#1a9a5b', OFFLINE: '#9aa7b8', MAINTENANCE: '#c98a06', RETIRED: '#d3434f' };

const stat = (label, value, note, cls = '', href) => {
  const body = h('div', { class: `card stat ${cls}` }, h('span', { class: 'label' }, label),
    h('span', { class: 'value' }, value), note ? h('span', { class: 'note' }, note) : null);
  return href ? h('a', { href, style: 'color:inherit;text-decoration:none' }, body) : body;
};

export async function render() {
  const [d, alerts] = await Promise.all([api.get('/dashboard'), api.get('/alerts', { open: true, size: 5 })]);
  const total = Math.max(d.devices, 1);
  const bar = h('div', { class: 'statusbar', role: 'img', 'aria-label': 'Dispositivos por estado' },
    Object.keys(COLORS).map((s) => h('span', { title: `${DEVICE_STATUS[s]}: ${d.devicesByStatus[s] ?? 0}`,
      style: `width:${((d.devicesByStatus[s] ?? 0) / total) * 100}%;background:${COLORS[s]}` })));
  const legend = h('div', { class: 'legend' }, Object.keys(COLORS).map((s) =>
    h('span', {}, h('i', { style: `background:${COLORS[s]}` }), `${DEVICE_STATUS[s]}: `, h('b', {}, d.devicesByStatus[s] ?? 0))));

  return h('div', { class: 'stack' },
    h('div', { class: 'grid cols-4' },
      stat('Edificios', d.buildings, null, '', '#/edificios'),
      stat('Aulas', d.classrooms, null, '', '#/aulas'),
      stat('Dispositivos', d.devices, `${d.staleDevices} sin señal`, '', '#/dispositivos'),
      stat('Usuarios activos', d.activeUsers, null, '', '#/usuarios')),
    h('div', { class: 'grid cols-4' },
      stat('Alertas abiertas', d.openAlerts, d.openAlerts ? 'Requieren atención' : 'Todo en orden', d.openAlerts ? 'alert' : 'ok', '#/alertas'),
      stat('Mantenimiento abierto', d.openMaintenanceRequests, 'Abiertas o en curso', '', '#/mantenimiento'),
      stat('Comandos pendientes', d.pendingCommands, 'Pendientes o enviados', '', '#/comandos'),
      stat('Dispositivos sin señal', d.staleDevices, 'En línea, sin reportar hace 15+ min', d.staleDevices ? 'alert' : 'ok', '#/dispositivos')),
    h('div', { class: 'grid cols-2' },
      h('div', { class: 'card card-pad' }, h('h3', {}, 'Dispositivos por estado'), bar, legend),
      h('div', { class: 'card' },
        h('div', { class: 'card-pad', style: 'padding-bottom:0' }, h('h3', {}, 'Alertas abiertas recientes')),
        alerts.content.length
          ? h('ul', { class: 'list' }, alerts.content.map((a) => h('li', {},
            badge(SEVERITY[a.severity], STATUS_COLOR[a.severity]),
            h('div', { class: 'grow' }, h('div', { class: 'title' }, a.ruleName),
              h('div', { class: 'muted small' }, `${a.deviceName} · valor ${a.observedValue} · ${ago(a.triggeredAt)}`)))))
          : empty('Sin alertas abiertas', 'Los umbrales configurados no se han superado.'))));
}
