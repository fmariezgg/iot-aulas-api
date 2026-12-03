import { api, fetchAll } from '../api.js';
import { h, table, pager, formModal, field, select, toast, toastError, refresh, num, badge, fmtDate, requireActor, STATUS_COLOR } from '../ui.js';
import { COMMAND_STATUS, label } from '../i18n.js';

let page = 0;
let status = '';

export async function render() {
  const [res, devices] = await Promise.all([api.get('/commands', { page, size: 10, status }), fetchAll('/devices')]);
  const actuators = devices.filter((d) => d.type === 'ACTUATOR' && d.status !== 'RETIRED');

  const openForm = () => {
    const actor = requireActor();
    if (!actor) return;
    formModal({
      title: 'Nuevo comando',
      build: () => [
        field('Actuador', select('deviceId', actuators.map((d) => [d.id, d.name]), '', 'Elige un actuador'), null, true),
        field('Tipo de comando', h('input', { name: 'type', maxlength: 50, required: true, placeholder: 'SET_TEMPERATURE' }), null, true),
        field('Parámetros', h('textarea', { name: 'payload', placeholder: '{"temperature": 22}', class: 'mono' }), 'JSON, opcional'),
      ],
      onSubmit: async (d) => {
        let payload = null;
        if (d.payload.trim()) {
          try { payload = JSON.parse(d.payload); } catch { throw { status: 400, code: 'INVALID_PAYLOAD' }; }
        }
        await api.post('/commands', { deviceId: num(d.deviceId), issuedBy: actor, type: d.type.trim(), payload });
        toast('Comando creado'); refresh();
      },
    });
  };

  const move = (c, to) => api.patch(`/commands/${c.id}/status`, { status: to })
    .then(() => { toast(`Comando: ${COMMAND_STATUS[to]}`); refresh(); }).catch(toastError);
  const fail = (c) => formModal({
    title: 'Marcar comando como fallido', submitLabel: 'Marcar fallido',
    build: () => [field('Motivo', h('input', { name: 'errorMessage', required: true }), null, true)],
    onSubmit: async (d) => { await api.patch(`/commands/${c.id}/status`, { status: 'FAILED', errorMessage: d.errorMessage.trim() }); toast('Comando marcado como fallido'); refresh(); },
  });

  const filter = select('s', Object.entries(COMMAND_STATUS), status, 'Todos los estados');
  filter.addEventListener('change', () => { status = filter.value; page = 0; refresh(); });

  return h('div', { class: 'stack' },
    h('div', { class: 'page-head' }, h('h2', {}, 'Comandos'), h('div', { class: 'toolbar' }, filter,
      h('button', { class: 'btn primary', onclick: openForm }, '+ Nuevo comando'))),
    h('div', { class: 'card' },
      table([
        { title: 'Comando', render: (c) => h('div', {}, h('b', {}, c.type), c.payload ? h('div', { class: 'mono muted' }, JSON.stringify(c.payload)) : null) },
        { title: 'Dispositivo', render: (c) => c.deviceName },
        { title: 'Emitido por', render: (c) => c.issuedByName },
        { title: 'Estado', render: (c) => h('div', {}, badge(label(COMMAND_STATUS, c.status), STATUS_COLOR[c.status]),
          c.errorMessage ? h('div', { class: 'small muted' }, c.errorMessage) : null) },
        { title: 'Fecha', render: (c) => fmtDate(c.issuedAt), class: 'nowrap' },
        { title: '', class: 'actions', render: (c) => h('span', {},
          c.status === 'PENDING' ? h('button', { class: 'btn sm', onclick: () => move(c, 'SENT') }, 'Marcar enviado') : null,
          c.status === 'SENT' ? h('button', { class: 'btn sm', onclick: () => move(c, 'ACKNOWLEDGED') }, 'Confirmar') : null,
          c.status === 'PENDING' || c.status === 'SENT' ? h('button', { class: 'btn sm danger', onclick: () => fail(c) }, 'Fallido') : null) },
      ], res.content, 'No hay comandos para este filtro'),
      pager(res, page, (p) => { page = p; refresh(); })));
}
