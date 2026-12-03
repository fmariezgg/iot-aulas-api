import { api, fetchAll } from '../api.js';
import { h, table, pager, formModal, field, select, toast, toastError, refresh, num, badge, fmtDate, fmtNum, ago, STATUS_COLOR, empty } from '../ui.js';
import { DEVICE_TYPES, DEVICE_STATUS, label } from '../i18n.js';
import { lineChart } from '../chart.js';

let page = 0;
let classroomId = '';

const typeOptions = Object.entries(DEVICE_TYPES);
const statusOptions = Object.entries(DEVICE_STATUS);

export async function render({ params }) {
  return params[0] ? detail(params[0]) : list();
}

async function list() {
  const [classrooms, res] = await Promise.all([fetchAll('/classrooms'), api.get('/devices', { page, size: 10, classroomId })]);
  const room = Object.fromEntries(classrooms.map((c) => [c.id, c.code]));

  const openForm = () => formModal({
    title: 'Nuevo dispositivo',
    build: () => [
      field('Aula', select('classroomId', classrooms.map((c) => [c.id, c.code]), classroomId, 'Elige un aula'), null, true),
      field('Tipo', select('type', typeOptions, 'TEMPERATURE'), null, true),
      field('Nombre', h('input', { name: 'name', maxlength: 100, required: true, placeholder: 'Sensor de temperatura' }), null, true),
      field('Tópico MQTT', h('input', { name: 'mqttTopic', maxlength: 200, placeholder: 'uam/a-101/temperature' }), 'opcional'),
      field('Estado inicial', select('status', statusOptions, 'OFFLINE')),
    ],
    onSubmit: async (d) => {
      await api.post('/devices', { classroomId: num(d.classroomId), type: d.type, name: d.name.trim(), mqttTopic: d.mqttTopic.trim() || null, status: d.status });
      toast('Dispositivo creado'); refresh();
    },
  });

  const filter = select('c', classrooms.map((c) => [c.id, c.code]), classroomId, 'Todas las aulas');
  filter.addEventListener('change', () => { classroomId = filter.value; page = 0; refresh(); });

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Dispositivos'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nuevo dispositivo'))),
    h('div', { class: 'card' },
      table([
        { title: 'Nombre', render: (d) => h('a', { href: `#/dispositivos/${d.id}` }, h('b', {}, d.name)) },
        { title: 'Tipo', render: (d) => label(DEVICE_TYPES, d.type) },
        { title: 'Aula', render: (d) => room[d.classroomId] ?? d.classroomId },
        { title: 'Estado', render: (d) => badge(label(DEVICE_STATUS, d.status), STATUS_COLOR[d.status]) },
        { title: 'Última señal', render: (d) => ago(d.lastSeenAt), class: 'nowrap' },
        { title: '', class: 'actions', render: (d) => h('a', { class: 'btn sm', href: `#/dispositivos/${d.id}` }, 'Detalle') },
      ], res.content, 'No hay dispositivos para este filtro'),
      pager(res, page, (p) => { page = p; refresh(); })));
}

async function detail(id) {
  const [device, latest, readings, metrics, classrooms] = await Promise.all([
    api.get(`/devices/${id}`), api.get(`/devices/${id}/latest`), api.get(`/devices/${id}/readings`, { size: 50 }),
    api.get('/metric-types'), fetchAll('/classrooms')]);
  const room = classrooms.find((c) => c.id === device.classroomId);
  const metricNames = Object.fromEntries(metrics.map((m) => [m.code, m]));

  const byMetric = {};
  for (const r of readings.content) (byMetric[r.metric] ??= []).push({ t: new Date(r.recordedAt), v: r.value, unit: r.unit });
  const chartMetric = latest[0]?.metric ?? Object.keys(byMetric)[0];
  const chartBox = h('div', {});
  const drawChart = (m) => {
    const pts = (byMetric[m] ?? []).slice().sort((a, b) => a.t - b.t);
    chartBox.replaceChildren(pts.length ? lineChart(pts, { unit: pts[0].unit ?? metricNames[m]?.unit ?? '' }) : empty('Sin lecturas', 'Registra una lectura manual para ver la gráfica.'));
  };
  drawChart(chartMetric);
  const metricSelect = select('m', Object.keys(byMetric).map((m) => [m, metricNames[m]?.displayName ?? m]), chartMetric);
  metricSelect.addEventListener('change', () => drawChart(metricSelect.value));

  const addReading = () => formModal({
    title: 'Registrar lectura manual',
    build: () => [
      field('Métrica', select('metric', metrics.map((m) => [m.code, `${m.displayName} (${m.unit ?? ''})`]), metrics[0]?.code), null, true),
      field('Valor', h('input', { name: 'value', type: 'number', step: 'any', required: true }), null, true),
    ],
    onSubmit: async (d) => {
      const m = metricNames[d.metric];
      await api.post(`/devices/${id}/readings`, { metric: d.metric, value: Number(d.value), unit: m?.unit ?? null });
      toast('Lectura registrada'); refresh();
    },
  });

  const changeStatus = (status) => api.patch(`/devices/${id}/status`, { status })
    .then(() => { toast(`Estado: ${DEVICE_STATUS[status]}`); refresh(); }).catch(toastError);
  const statusSelect = select('s', statusOptions, device.status);
  statusSelect.addEventListener('change', () => changeStatus(statusSelect.value));

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' },
      h('a', { class: 'btn sm', href: '#/dispositivos' }, '← Dispositivos'),
      h('h2', {}, device.name, ' ', h('span', { class: 'sub' }, `${label(DEVICE_TYPES, device.type)} · Aula ${room?.code ?? device.classroomId}`)),
      badge(label(DEVICE_STATUS, device.status), STATUS_COLOR[device.status]),
      h('label', { class: 'toolbar muted small' }, 'Cambiar estado', statusSelect)),
    h('div', { class: 'grid cols-4' }, latest.length
      ? latest.map((l) => h('div', { class: 'card metric-card' }, h('div', { class: 'name' }, l.displayName),
        h('div', { class: 'val' }, fmtNum(l.value), ' ', h('small', {}, l.unit ?? '')), h('div', { class: 'muted small' }, ago(l.recordedAt))))
      : h('div', { class: 'card' }, empty('Sin valores actuales', 'Este dispositivo aún no ha reportado lecturas.'))),
    h('div', { class: 'card card-pad' },
      h('div', { class: 'page-head' }, h('h3', { style: 'margin:0;flex:1' }, 'Lecturas recientes'),
        Object.keys(byMetric).length ? metricSelect : null,
        h('button', { class: 'btn primary sm', onclick: addReading }, '+ Lectura manual')),
      chartBox),
    h('div', { class: 'card' },
      h('div', { class: 'card-pad', style: 'padding-bottom:0' }, h('h3', {}, 'Historial')),
      table([
        { title: 'Fecha', render: (r) => fmtDate(r.recordedAt), class: 'nowrap' },
        { title: 'Métrica', render: (r) => metricNames[r.metric]?.displayName ?? r.metric },
        { title: 'Valor', render: (r) => `${fmtNum(r.value)} ${r.unit ?? ''}` },
      ], readings.content.slice(0, 15), 'Sin lecturas'),
      h('div', { class: 'pager' }, h('span', { class: 'mono' }, `Tópico: ${device.mqttTopic ?? '—'} · creado ${fmtDate(device.createdAt)}`))));
}
