import { api } from '../api.js';
import { h, table, pager, select, refresh, fmtDate } from '../ui.js';
import { ACTIONS, ENTITY_TYPES, label } from '../i18n.js';

let page = 0;
let entityType = '';

export async function render() {
  const res = await api.get('/audit-log', { page, size: 15, entityType });
  const filter = select('e', Object.entries(ENTITY_TYPES), entityType, 'Todas las entidades');
  filter.addEventListener('change', () => { entityType = filter.value; page = 0; refresh(); });
  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Registro de auditoría'), h('div', { class: 'toolbar' }, filter)),
    h('div', { class: 'card' },
      table([
        { title: 'Fecha', render: (a) => fmtDate(a.createdAt), class: 'nowrap' },
        { title: 'Acción', render: (a) => h('b', {}, label(ACTIONS, a.action)) },
        { title: 'Entidad', render: (a) => `${label(ENTITY_TYPES, a.entityType)}${a.entityId ? ' #' + a.entityId : ''}` },
        { title: 'Usuario', render: (a) => a.userName ?? 'Sistema' },
        { title: 'Detalle', render: (a) => h('span', { class: 'mono muted' }, a.detail ? Object.entries(a.detail).map(([k, v]) => `${k}: ${v}`).join(' · ') : '') },
      ], res.content, 'Sin eventos registrados'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
