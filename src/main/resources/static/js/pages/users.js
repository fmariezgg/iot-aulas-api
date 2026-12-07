import { api } from '../api.js';
import { h, table, pager, formModal, field, select, toast, toastError, refresh, badge, fmtDate } from '../ui.js';
import { ROLES, label } from '../i18n.js';

let page = 0;
let role = '';

export async function render() {
  const res = await api.get('/users', { page, size: 10, role });

  const openForm = () => formModal({
    title: 'Nuevo usuario',
    build: () => [
      field('Nombre', h('input', { name: 'name', maxlength: 100, required: true }), null, true),
      field('Correo', h('input', { name: 'email', type: 'email', maxlength: 150, required: true }), null, true),
      field('Contraseña', h('input', { name: 'password', type: 'password', minlength: 8, required: true, autocomplete: 'new-password' }), 'mínimo 8 caracteres', true),
      field('Rol', select('role', Object.entries(ROLES), 'TEACHER'), null, true),
    ],
    onSubmit: async (d) => {
      await api.post('/users', { name: d.name.trim(), email: d.email.trim(), password: d.password, role: d.role });
      toast('Usuario creado'); window.dispatchEvent(new Event('actors-changed')); refresh();
    },
  });

  const toggle = (u) => api.patch(`/users/${u.id}/active`, { active: !u.active })
    .then(() => { toast(u.active ? 'Usuario desactivado' : 'Usuario activado'); window.dispatchEvent(new Event('actors-changed')); refresh(); }).catch(toastError);

  const filter = select('r', Object.entries(ROLES), role, 'Todos los roles');
  filter.addEventListener('change', () => { role = filter.value; page = 0; refresh(); });

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Usuarios'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nuevo usuario'))),
    h('div', { class: 'card' },
      table([
        { title: 'Nombre', render: (u) => h('b', {}, u.name) },
        { title: 'Correo', render: (u) => u.email },
        { title: 'Rol', render: (u) => badge(label(ROLES, u.role), 'teal') },
        { title: 'Estado', render: (u) => badge(u.active ? 'Activo' : 'Inactivo', u.active ? 'green' : 'gray') },
        { title: 'Creado', render: (u) => fmtDate(u.createdAt), class: 'nowrap' },
        { title: '', class: 'actions', render: (u) => h('button', { class: 'btn sm', onclick: () => toggle(u) }, u.active ? 'Desactivar' : 'Activar') },
      ], res.content, 'No hay usuarios para este filtro'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
