// "Actuar como": there is no login yet, so actions that need a user use the one chosen in the top bar.

const KEY = 'iot-aulas.actor';
let actors = [];

export const state = {
  get actors() { return actors; },
  set actors(list) { actors = list; },
  get actorId() { const v = localStorage.getItem(KEY); return v ? Number(v) : null; },
  set actorId(id) { id ? localStorage.setItem(KEY, String(id)) : localStorage.removeItem(KEY); },
  get actor() { return actors.find((u) => u.id === this.actorId) ?? null; },
};
