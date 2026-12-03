import { api, fetchAll } from '../api.js';
import { h, table, pager, formModal, field, select, toast, refresh, num, badge } from '../ui.js';

let page = 0;
let buildingId = '';

export async function render() {
  const [buildings, res] = await Promise.all([fetchAll('/buildings'),
    api.get('/classrooms', { page, size: 10, buildingId })]);
  const bName = Object.fromEntries(buildings.map((b) => [b.id, b.name]));

  const openForm = () => formModal({
    title: 'Nueva aula',
    build: () => [
      field('Edificio', select('buildingId', buildings.map((b) => [b.id, b.name]), buildingId, 'Elige un edificio'), null, true),
      field('Código', h('input', { name: 'code', maxlength: 30, required: true, placeholder: 'A-101' }), null, true),
      field('Piso', h('input', { name: 'floor', type: 'number', min: 0, value: 1 }), null, true),
      field('Capacidad', h('input', { name: 'capacity', type: 'number', min: 1, value: 30 }), null, true),
    ],
    onSubmit: async (d) => {
      await api.post('/classrooms', { buildingId: num(d.buildingId), code: d.code.trim(), floor: num(d.floor), capacity: num(d.capacity) });
      toast('Aula creada'); refresh();
    },
  });

  const filter = select('b', buildings.map((b) => [b.id, b.name]), buildingId, 'Todos los edificios');
  filter.addEventListener('change', () => { buildingId = filter.value; page = 0; refresh(); });

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Aulas'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nueva aula'))),
    h('div', { class: 'card' },
      table([
        { title: 'Código', render: (c) => h('b', {}, c.code) },
        { title: 'Edificio', render: (c) => bName[c.buildingId] ?? c.buildingId },
        { title: 'Piso', render: (c) => c.floor },
        { title: 'Capacidad', render: (c) => `${c.capacity} personas` },
        { title: 'Estado', render: (c) => badge(c.active ? 'Activa' : 'Inactiva', c.active ? 'green' : 'gray') },
        { title: '', class: 'actions', render: (c) => h('a', { class: 'btn sm', href: '#/dispositivos' }, 'Dispositivos') },
      ], res.content, 'No hay aulas para este filtro'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
