// Small DOM helpers: element builder, toasts, modal forms, tables, badges, formatting.
import { describeError } from './i18n.js';

export function h(tag, attrs, ...children) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs ?? {})) {
    if (v === undefined || v === null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
    else if (k === 'value') el.value = v;
    else if (v === true) el.setAttribute(k, '');
    else el.setAttribute(k, v);
  }
  for (const c of children.flat()) {
    if (c === null || c === undefined || c === false) continue;
    el.append(c.nodeType ? c : document.createTextNode(String(c)));
  }
  return el;
}

export const clear = (el) => { el.replaceChildren(); return el; };

export function toast(message, kind = 'ok') {
  const t = h('div', { class: `toast ${kind}`, role: 'status' }, message);
  document.getElementById('toasts').append(t);
  setTimeout(() => t.remove(), kind === 'error' ? 6000 : 3200);
}

export function toastError(err) {
  const { message, details } = describeError(err);
  toast([message, ...details].join(' '), 'error');
}

const dateFmt = new Intl.DateTimeFormat('es-NI', { dateStyle: 'medium', timeStyle: 'short' });
export const fmtDate = (iso) => (iso ? dateFmt.format(new Date(iso)) : '—');
export const fmtTime = (t) => (t ? t.slice(0, 5) : '—');
export function fmtNum(n, digits = 1) {
  return typeof n === 'number' ? n.toLocaleString('es-NI', { maximumFractionDigits: digits }) : '—';
}
export function ago(iso) {
  if (!iso) return 'nunca';
  const s = Math.max(0, (Date.now() - new Date(iso).getTime()) / 1000);
  if (s < 60) return 'hace un momento';
  if (s < 3600) return `hace ${Math.floor(s / 60)} min`;
  if (s < 86400) return `hace ${Math.floor(s / 3600)} h`;
  return `hace ${Math.floor(s / 86400)} d`;
}

export const badge = (text, color = 'gray') => h('span', { class: `badge ${color}` }, text);
export const STATUS_COLOR = {
  ONLINE: 'green', OFFLINE: 'gray', MAINTENANCE: 'amber', RETIRED: 'red',
  PENDING: 'amber', SENT: 'blue', ACKNOWLEDGED: 'green', FAILED: 'red',
  OPEN: 'amber', IN_PROGRESS: 'blue', RESOLVED: 'green', CLOSED: 'gray',
  LOW: 'gray', MEDIUM: 'blue', HIGH: 'amber', URGENT: 'red',
};

export function empty(title, hint) {
  return h('div', { class: 'empty' }, h('strong', {}, title), hint ?? '');
}

/** columns: [{ title, render(row) -> node|string, class }]; renders a table or an empty state. */
export function table(columns, rows, emptyMsg = 'Sin registros') {
  if (!rows.length) return empty(emptyMsg);
  return h('div', { class: 'table-wrap' }, h('table', {},
    h('thead', {}, h('tr', {}, columns.map((c) => h('th', { class: c.class }, c.title)))),
    h('tbody', {}, rows.map((r) => h('tr', {}, columns.map((c) => h('td', { class: c.class }, c.render(r))))))));
}

/** Prev/next pager for a PageResponse. */
export function pager(res, page, onPage) {
  return h('div', { class: 'pager' },
    h('span', {}, `${res.totalElements} registro${res.totalElements === 1 ? '' : 's'} · página ${page + 1} de ${Math.max(res.totalPages, 1)}`),
    h('div', { class: 'btns' },
      h('button', { class: 'btn sm', disabled: page === 0, onclick: () => onPage(page - 1) }, '← Anterior'),
      h('button', { class: 'btn sm', disabled: res.last, onclick: () => onPage(page + 1) }, 'Siguiente →')));
}

export function field(label, control, hint, required) {
  return h('label', { class: 'field' },
    h('span', {}, label, required ? h('b', { class: 'req' }, ' *') : '', hint ? h('em', { class: 'hint' }, ' ' + hint) : ''),
    control);
}
export const opt = (value, text, selected) => h('option', { value, selected: selected ? true : undefined }, text);
export function select(name, options, current, placeholder) {
  return h('select', { name }, placeholder !== undefined ? opt('', placeholder) : null,
    options.map(([v, t]) => opt(v, t, String(v) === String(current))));
}

/**
 * Opens a modal with a form. `build(form)` returns the field nodes; `onSubmit(data)` returns a promise.
 * API errors are shown inside the modal in Spanish and the modal stays open.
 */
export function formModal({ title, build, submitLabel = 'Guardar', onSubmit }) {
  const root = document.getElementById('modal-root');
  const errorBox = h('div', {});
  const form = h('form', { novalidate: true });
  form.append(errorBox, ...build(form));
  const close = () => { root.replaceChildren(); document.removeEventListener('keydown', onKey); };
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  const submit = h('button', { class: 'btn primary', type: 'submit' }, submitLabel);
  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form).entries());
    submit.disabled = true;
    errorBox.replaceChildren();
    try {
      await onSubmit(data);
      close();
    } catch (err) {
      const { message, details } = describeError(err);
      errorBox.replaceChildren(h('div', { class: 'form-error', role: 'alert' }, message,
        details.length ? h('ul', {}, details.map((d) => h('li', {}, d))) : null));
    } finally {
      submit.disabled = false;
    }
  });
  const modal = h('div', { class: 'modal', role: 'dialog', 'aria-modal': 'true', 'aria-label': title },
    h('header', {}, h('h3', {}, title), h('button', { type: 'button', 'aria-label': 'Cerrar', onclick: close }, '×')),
    h('div', { class: 'body' }, form),
    h('footer', {}, h('button', { class: 'btn', type: 'button', onclick: close }, 'Cancelar'), submit));
  submit.addEventListener('click', (e) => { e.preventDefault(); form.requestSubmit(); });
  root.replaceChildren(h('div', { class: 'modal-back', onmousedown: (e) => { if (e.target.classList.contains('modal-back')) close(); } }, modal));
  document.addEventListener('keydown', onKey);
  form.querySelector('input,select,textarea')?.focus();
}

/** Simple confirm dialog (custom, never window.confirm which would block browser automation). */
export function confirmModal({ title, message, confirmLabel = 'Confirmar', danger = false, onConfirm }) {
  formModal({
    title, submitLabel: confirmLabel,
    build: () => [h('p', {}, message)],
    onSubmit: onConfirm,
  });
  if (danger) document.querySelector('#modal-root .btn.primary')?.classList.add('danger');
}

export const num = (v) => (v === '' || v === undefined ? null : Number(v));
export const orNull = (v) => (v === '' || v === undefined ? null : v);

/** Re-renders the current route (the router listens to hashchange). */
export const refresh = () => window.dispatchEvent(new HashChangeEvent('hashchange'));

/** Id of the "actuar como" user, or null after showing a hint when none is selected. */
import { state } from './state.js';
export function requireActor() {
  if (state.actorId) return state.actorId;
  toast('Elige un usuario en "Actuar como" (arriba a la derecha) para registrar esta acción.', 'error');
  return null;
}
