const MIN_SWIPE = 72;
const FLATNESS = 1.5;
const EDGE = 24;
const DRAGGED = ".rack, .tile.pending";

export function onSwipe(el, swiped) {
  let from = null;
  const start = (e) => (from = startOf(e));
  const end = (e) => {
    const moved = from && movedTo(from, e.changedTouches[0]);
    from = null;
    if (moved && isSwipe(moved)) swiped(moved.x < 0);
  };
  const cancel = () => (from = null);
  el.addEventListener("touchstart", start, { passive: true });
  el.addEventListener("touchend", end);
  el.addEventListener("touchcancel", cancel);
  return () => (el.removeEventListener("touchstart", start), el.removeEventListener("touchend", end), el.removeEventListener("touchcancel", cancel));
}

function startOf(e) {
  const { clientX: x, clientY: y } = e.touches[0];
  const zoomed = (window.visualViewport?.scale ?? 1) > 1.01;
  const atEdge = x < EDGE || x > window.innerWidth - EDGE;
  if (e.touches.length > 1 || zoomed || atEdge || e.target.closest(DRAGGED)) return null;
  return { x, y };
}

function movedTo(from, touch) {
  return { x: touch.clientX - from.x, y: touch.clientY - from.y };
}

export function isSwipe({ x, y }) {
  return Math.abs(x) >= MIN_SWIPE && Math.abs(x) >= Math.abs(y) * FLATNESS;
}
