import { onlineChip } from "./screens/home.js";

const LAPTOP = "(min-width: 900px) and (min-aspect-ratio: 1/1)";
const SLOTS = ".head-actions";
let chip = null;
let queued = false;

export function watchHeadChip() {
  new MutationObserver(schedule).observe(document.getElementById("app"), { childList: true, subtree: true });
  addEventListener("resize", schedule);
}

function schedule() {
  if (queued) return;
  queued = true;
  requestAnimationFrame(() => ((queued = false), place()));
}

function place() {
  const head = targetHead();
  if (!head) return chip?.el.remove();
  chip ??= compactChip();
  const slot = head.querySelector(`:scope > :is(${SLOTS})`);
  chip.el.classList.toggle("compact", !!slot && !head.closest(".section-main"));
  if (chip.el.parentElement === head && chip.el.nextElementSibling === slot) return;
  head.insertBefore(chip.el, slot);
}

function targetHead() {
  if (matchMedia(LAPTOP).matches && document.querySelector(".desk-actions")?.getClientRects().length) return null;
  const heads = [...document.querySelectorAll("#app .screen-head")].filter((el) => !el.closest(".dialog, .review-head") && !el.querySelector(":scope > .online-chip:not(.head-chip)"));
  return heads[0] ?? null;
}

function compactChip() {
  const made = onlineChip();
  made.el.classList.add("head-chip");
  return made;
}
