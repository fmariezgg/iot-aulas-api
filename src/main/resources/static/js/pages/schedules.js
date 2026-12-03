import { api, fetchAll } from '../api.js';
import { h, formModal, field, select, toast, toastError, refresh, num, empty, fmtTime, confirmModal } from '../ui.js';
import { DAYS } from '../i18n.js';

let classroomId = '';

export async function render() {
  const [classrooms, teachers] = await Promise.all([fetchAll('/classrooms'), fetchAll('/users', { role: 'TEACHER' })]);
  if (!classroomId && classrooms[0]) classroomId = String(classrooms[0].id);
  const items = classroomId ? await fetchAll('/schedules', { classroomId }) : [];
  const dayKeys = Object.keys(DAYS);

  const openForm = () => formModal({
    title: 'Nuevo horario',
    build: () => [
      field('Aula', select('classroomId', classrooms.map((c) => [c.id, c.code]), classroomId, 'Elige un aula'), null, true),
      field('Docente', select('teacherId', teachers.filter((t) => t.active).map((t) => [t.id, t.name]), '', 'Elige un docente'), null, true),
      field('Asignatura', h('input', { name: 'courseName', maxlength: 100, required: true }), null, true),
      field('Día', select('dayOfWeek', Object.entries(DAYS), 'MONDAY'), null, true),
      h('div', { class: 'grid cols-2' },
        field('Inicio', h('input', { name: 'startTime', type: 'time', required: true, value: '08:00' }), null, true),
        field('Fin', h('input', { name: 'endTime', type: 'time', required: true, value: '10:00' }), null, true)),
    ],
    onSubmit: async (d) => {
      await api.post('/schedules', { classroomId: num(d.classroomId), teacherId: num(d.teacherId), courseName: d.courseName.trim(),
        dayOfWeek: d.dayOfWeek, startTime: d.startTime, endTime: d.endTime });
      toast('Horario creado'); refresh();
    },
  });

  const remove = (s) => confirmModal({
    title: 'Eliminar horario', danger: true, confirmLabel: 'Eliminar',
    message: `¿Eliminar "${s.courseName}" (${DAYS[s.dayOfWeek]} ${fmtTime(s.startTime)}–${fmtTime(s.endTime)})?`,
    onConfirm: async () => { await api.del(`/schedules/${s.id}`); toast('Horario eliminado'); refresh(); },
  });

  const filter = select('c', classrooms.map((c) => [c.id, c.code]), classroomId);
  filter.addEventListener('change', () => { classroomId = filter.value; refresh(); });

  const week = h('div', { class: 'week' }, dayKeys.map((day) => h('div', { class: 'day' }, h('h4', {}, DAYS[day]),
    items.filter((s) => s.dayOfWeek === day).sort((a, b) => a.startTime.localeCompare(b.startTime)).map((s) =>
      h('div', { class: 'block' }, h('button', { class: 'x', 'aria-label': 'Eliminar', title: 'Eliminar', onclick: () => remove(s) }, '×'),
        h('b', {}, s.courseName), `${fmtTime(s.startTime)}–${fmtTime(s.endTime)}`, h('br'), s.teacherName)))));

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Horarios por aula'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nuevo horario'))),
    h('div', { class: 'card card-pad' }, classrooms.length ? week : empty('Primero crea un aula')),
    items.length ? null : h('p', { class: 'muted small' }, 'Esta aula aún no tiene clases programadas. Un aula no admite dos clases que se solapen en el mismo día.'));
}
