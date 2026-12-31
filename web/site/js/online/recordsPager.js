import { h } from "../dom.js";

const TURN_MS = 5000;
const SETTLE_MS = 120;

export function recordsPager(pages) {
  let current = 0;
  let timer = null;
  const tabs = pages.map(({ label }, i) => h("button.period-tab", { role: "tab", onclick: () => (stop(), show(i)) }, label));
  const track = h("div.records-pages", {}, pages.map(({ content }) => h("div.records-page", {}, content)));
  const el = h("div.records", {}, pages.length > 1 ? h("div.period-tabs", { role: "tablist" }, tabs) : null, track);

  const mark = (i) => {
    current = i;
    tabs.forEach((tab, at) => (tab.classList.toggle("selected", at === i), tab.setAttribute("aria-selected", String(at === i))));
    [...track.children].forEach((page, at) => (page.inert = at !== i));
  };
  const show = (i) => {
    mark(i);
    track.scrollTo({ left: i * track.clientWidth, behavior: "smooth" });
  };
  const stop = () => (clearInterval(timer), (timer = null));
  const turn = () => {
    if (!el.isConnected) return stop();
    if (!document.hidden && !pointed(track)) show(nextPage(pages, current));
  };
  const start = () => {
    if (pages.length > 1) timer = setInterval(turn, TURN_MS);
  };
  let settling = null;
  const settle = () => !timer && track.clientWidth && mark(Math.round(track.scrollLeft / track.clientWidth));

  track.addEventListener("touchmove", stop, { passive: true });
  track.addEventListener("wheel", (e) => e.deltaX && stop(), { passive: true });
  track.addEventListener("scroll", () => (clearTimeout(settling), (settling = setTimeout(settle, SETTLE_MS))), { passive: true });
  mark(0);
  return { el, start, stop };
}

export function nextPage(pages, current) {
  const ahead = pages.map((_, i) => (current + 1 + i) % pages.length);
  return ahead.find((i) => !pages[i].empty) ?? current;
}

function pointed(track) {
  return window.matchMedia("(hover: hover)").matches && track.matches(":hover");
}
