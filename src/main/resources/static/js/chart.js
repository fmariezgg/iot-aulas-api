// Dependency-free SVG line chart. points: [{ t: Date|ms, v: number }] sorted ascending.
const NS = 'http://www.w3.org/2000/svg';
const svg = (tag, attrs = {}, text) => {
  const el = document.createElementNS(NS, tag);
  for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v);
  if (text !== undefined) el.textContent = text;
  return el;
};

export function lineChart(points, { unit = '', width = 640, height = 220 } = {}) {
  const root = svg('svg', { viewBox: `0 0 ${width} ${height}`, class: 'chart', role: 'img', 'aria-label': 'Gráfica de lecturas' });
  if (!points.length) return root;
  const m = { top: 14, right: 14, bottom: 26, left: 46 };
  const w = width - m.left - m.right;
  const hgt = height - m.top - m.bottom;
  const ts = points.map((p) => +p.t);
  const vs = points.map((p) => p.v);
  let min = Math.min(...vs);
  let max = Math.max(...vs);
  if (min === max) { min -= 1; max += 1; }
  const pad = (max - min) * 0.1;
  min -= pad; max += pad;
  const t0 = Math.min(...ts);
  const t1 = Math.max(...ts);
  const x = (t) => m.left + (t1 === t0 ? w / 2 : ((t - t0) / (t1 - t0)) * w);
  const y = (v) => m.top + hgt - ((v - min) / (max - min)) * hgt;

  for (let i = 0; i <= 4; i++) {
    const v = min + ((max - min) * i) / 4;
    root.append(svg('line', { class: 'grid-line', x1: m.left, x2: width - m.right, y1: y(v), y2: y(v) }));
    root.append(svg('text', { class: 'axis', x: m.left - 6, y: y(v) + 3, 'text-anchor': 'end' }, v.toFixed(1)));
  }
  const fmt = new Intl.DateTimeFormat('es-NI', { hour: '2-digit', minute: '2-digit' });
  [t0, (t0 + t1) / 2, t1].forEach((t, i) => root.append(
    svg('text', { class: 'axis', x: x(t), y: height - 8, 'text-anchor': i === 0 ? 'start' : i === 2 ? 'end' : 'middle' }, fmt.format(new Date(t)))));

  const path = points.map((p, i) => `${i ? 'L' : 'M'}${x(+p.t).toFixed(1)},${y(p.v).toFixed(1)}`).join(' ');
  root.append(svg('path', { class: 'area', d: `${path} L${x(t1)},${m.top + hgt} L${x(t0)},${m.top + hgt} Z` }));
  root.append(svg('path', { class: 'line', d: path }));
  for (const p of points) {
    const dot = svg('circle', { class: 'dot', cx: x(+p.t), cy: y(p.v), r: 3 });
    dot.append(svg('title', {}, `${p.v}${unit ? ' ' + unit : ''} · ${new Intl.DateTimeFormat('es-NI', { dateStyle: 'short', timeStyle: 'short' }).format(new Date(p.t))}`));
    root.append(dot);
  }
  return root;
}
