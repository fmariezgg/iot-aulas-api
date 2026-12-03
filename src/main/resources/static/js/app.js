// Entry point: hash router, sidebar, "actuar como" selector.
import { fetchAll } from './api.js';
import { state } from './state.js';
import { h, clear, toastError, opt } from './ui.js';
import { ROLES } from './i18n.js';

import * as dashboard from './pages/dashboard.js';
import * as buildings from './pages/buildings.js';
import * as classrooms from './pages/classrooms.js';
import * as devices from './pages/devices.js';
import * as schedules from './pages/schedules.js';
import * as maintenance from './pages/maintenance.js';
import * as commands from './pages/commands.js';
import * as alerts from './pages/alerts.js';
import * as users from './pages/users.js';
import * as audit from './pages/audit.js';

const ROUTES = [
  { path: 'panel', title: 'Panel', icon: '▦', page: dashboard },
  { sep: 'Infraestructura' },
  { path: 'edificios', title: 'Edificios', icon: '🏢', page: buildings },
  { path: 'aulas', title: 'Aulas', icon: '🚪', page: classrooms },
  { path: 'dispositivos', title: 'Dispositivos', icon: '📡', page: devices },
  { sep: 'Operación' },
  { path: 'horarios', title: 'Horarios', icon: '🗓', page: schedules },
  { path: 'mantenimiento', title: 'Mantenimiento', icon: '🛠', page: maintenance },
  { path: 'comandos', title: 'Comandos', icon: '⚡', page: commands },
  { path: 'alertas', title: 'Alertas', icon: '🔔', page: alerts },
  { sep: 'Administración' },
  { path: 'usuarios', title: 'Usuarios', icon: '👥', page: users },
  { path: 'auditoria', title: 'Auditoría', icon: '📋', page: audit },
];

const view = document.getElementById('view');
const nav = document.getElementById('nav');
let renderToken = 0;

function buildNav() {
  nav.append(...ROUTES.map((r) => (r.sep
    ? h('div', { class: 'nav-sep' }, r.sep)
    : h('a', { href: `#/${r.path}`, 'data-path': r.path }, h('span', { class: 'ico', 'aria-hidden': 'true' }, r.icon), r.title))));
}

async function route() {
  const [, path = 'panel', ...rest] = location.hash.replace(/^#/, '').split('/');
  const entry = ROUTES.find((r) => r.path === path) ?? ROUTES[0];
  document.querySelectorAll('#nav a').forEach((a) => a.classList.toggle('active', a.dataset.path === entry.path));
  document.getElementById('page-title').textContent = entry.title;
  document.title = `${entry.title} · Aulas IoT`;
  document.getElementById('sidebar').classList.remove('open');
  const token = ++renderToken;
  clear(view).append(h('div', { class: 'loading' }, 'Cargando…'));
  try {
    const node = await entry.page.render({ params: rest });
    if (token !== renderToken) return; // a newer navigation won
    clear(view).append(node);
  } catch (err) {
    if (token !== renderToken) return;
    clear(view).append(h('div', { class: 'card card-pad' }, 'No se pudo cargar esta pantalla.'));
    toastError(err);
  }
  view.focus({ preventScroll: true });
}

/** Re-render the current page (pages call this after a change). */
export const refresh = () => route();
window.addEventListener('hashchange', route);

async function loadActors() {
  const select = document.getElementById('actor');
  try {
    state.actors = (await fetchAll('/users', { }, 10)).filter((u) => u.active);
  } catch (err) {
    toastError(err);
  }
  select.replaceChildren(opt('', '— elegir usuario —'),
    ...state.actors.map((u) => opt(u.id, `${u.name} (${ROLES[u.role] ?? u.role})`, u.id === state.actorId)));
  if (!state.actor) state.actorId = state.actors.find((u) => u.role === 'ADMIN')?.id ?? null;
  select.value = state.actorId ?? '';
  select.onchange = () => { state.actorId = select.value ? Number(select.value) : null; };
}
window.addEventListener('actors-changed', loadActors);

document.getElementById('menu-btn').addEventListener('click', () => document.getElementById('sidebar').classList.toggle('open'));
buildNav();
await loadActors();
if (!location.hash) location.hash = '#/panel';
route();
