import { api } from '../api.js';
import { h, table, pager, formModal, field, toast, refresh, fmtDate } from '../ui.js';

let page = 0;

function openForm() {
  formModal({
    title: 'Nuevo edificio',
    build: () => [
      field('Nombre', h('input', { name: 'name', maxlength: 100, required: true }), null, true),
      field('Dirección', h('input', { name: 'address', maxlength: 200, required: true }), null, true),
    ],
    onSubmit: async (d) => { await api.post('/buildings', { name: d.name.trim(), address: d.address.trim() }); toast('Edificio creado'); refresh(); },
  });
}

export async function render() {
  const res = await api.get('/buildings', { page, size: 10 });
  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Edificios'),
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nuevo edificio')),
    h('div', { class: 'card' },
      table([
        { title: 'Nombre', render: (b) => h('b', {}, b.name) },
        { title: 'Dirección', render: (b) => b.address },
        { title: 'Creado', render: (b) => fmtDate(b.createdAt), class: 'nowrap' },
        { title: '', class: 'actions', render: (b) => h('a', { class: 'btn sm', href: `#/aulas` }, 'Ver aulas') },
      ], res.content, 'Aún no hay edificios'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
