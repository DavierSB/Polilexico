const MAX = 21;
const MIN = 15;
const MOBILE = "(max-width: 899px)";
let queued = false;

export function watchTitles() {
  new MutationObserver(schedule).observe(document.body, { childList: true, subtree: true });
  addEventListener("resize", schedule);
}

function schedule() {
  if (queued) return;
  queued = true;
  requestAnimationFrame(() => ((queued = false), fitAll()));
}

function fitAll() {
  const mobile = matchMedia(MOBILE).matches;
  document.querySelectorAll(".screen-head h1").forEach((title) => (mobile && !title.closest(".review-head") ? fit(title) : (title.style.fontSize = "")));
}

function fit(title) {
  let size = MAX;
  title.style.fontSize = `${size}px`;
  while (size > MIN && title.scrollWidth > title.clientWidth) title.style.fontSize = `${--size}px`;
}
