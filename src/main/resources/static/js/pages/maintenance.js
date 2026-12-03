import { api, fetchAll } from '../api.js';
import { h, table, pager, formModal, field, select, toast, toastError, refresh, num, orNull, badge, fmtDate, requireActor, STATUS_COLOR } from '../ui.js';
import { REQUEST_STATUS, PRIORITY, label } from '../i18n.js';

let page = 0;
let status = '';

const NEXT = { OPEN: ['IN_PROGRESS', 'CLOSED'], IN_PROGRESS: ['RESOLVED', 'CLOSED'], RESOLVED: ['CLOSED', 'IN_PROGRESS'], CLOSED: [] };

export async function render() {
  const [res, classrooms, devices, technicians] = await Promise.all([
    api.get('/maintenance-requests', { page, size: 10, status }), fetchAll('/classrooms'), fetchAll('/devices'),
    fetchAll('/users', { role: 'TECHNICIAN' })]);

  const openForm = () => {
    const actor = requireActor();
    if (!actor) return;
    formModal({
      title: 'Nueva solicitud de mantenimiento',
      build: () => [
        field('Aula', select('classroomId', classrooms.map((c) => [c.id, c.code]), '', 'Elige un aula'), null, true),
        field('Dispositivo', select('deviceId', devices.map((d) => [d.id, d.name]), '', 'Ninguno'), 'opcional'),
        field('Título', h('input', { name: 'title', maxlength: 150, required: true }), null, true),
        field('Descripción', h('textarea', { name: 'description' }), 'opcional'),
        field('Prioridad', select('priority', Object.entries(PRIORITY), 'MEDIUM'), null, true),
      ],
      onSubmit: async (d) => {
        await api.post('/maintenance-requests', { classroomId: num(d.classroomId), deviceId: num(d.deviceId), createdBy: actor,
          title: d.title.trim(), description: orNull(d.description.trim()), priority: d.priority });
        toast('Solicitud creada'); refresh();
      },
    });
  };

  const assign = (r) => formModal({
    title: `Asignar técnico · ${r.title}`, submitLabel: 'Asignar',
    build: () => [field('Técnico', select('technicianId', technicians.filter((t) => t.active).map((t) => [t.id, t.name]), r.assignedTo ?? '', 'Elige un técnico'), 'La solicitud pasará a "En curso"', true)],
    onSubmit: async (d) => { await api.patch(`/maintenance-requests/${r.id}/assign`, { technicianId: num(d.technicianId) }); toast('Técnico asignado'); refresh(); },
  });

  const move = (r, to) => api.patch(`/maintenance-requests/${r.id}/status`, { status: to })
    .then(() => { toast(`Solicitud: ${REQUEST_STATUS[to]}`); refresh(); }).catch(toastError);

  const filter = select('s', Object.entries(REQUEST_STATUS), status, 'Todos los estados');
  filter.addEventListener('change', () => { status = filter.value; page = 0; refresh(); });

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Mantenimiento'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nueva solicitud'))),
    h('div', { class: 'card' },
      table([
        { title: 'Solicitud', render: (r) => h('div', {}, h('b', {}, r.title), r.description ? h('div', { class: 'muted small' }, r.description) : null) },
        { title: 'Aula', render: (r) => r.classroomCode + (r.deviceName ? ` · ${r.deviceName}` : '') },
        { title: 'Prioridad', render: (r) => badge(label(PRIORITY, r.priority), STATUS_COLOR[r.priority]) },
        { title: 'Estado', render: (r) => badge(label(REQUEST_STATUS, r.status), STATUS_COLOR[r.status]) },
        { title: 'Técnico', render: (r) => r.assignedToName ?? '—' },
        { title: 'Creada', render: (r) => fmtDate(r.createdAt), class: 'nowrap' },
        { title: '', class: 'actions', render: (r) => h('span', {},
          r.status !== 'CLOSED' ? h('button', { class: 'btn sm', onclick: () => assign(r) }, 'Asignar') : null,
          NEXT[r.status].map((s) => h('button', { class: 'btn sm', onclick: () => move(r, s) }, REQUEST_STATUS[s]))) },
      ], res.content, 'No hay solicitudes para este filtro'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
