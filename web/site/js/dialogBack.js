const open = [];
const queued = [];
let pending = false;
let nextId = 1;
if (history.state?.dialog) history.replaceState({ ...history.state, dialog: null }, "");

addEventListener("popstate", () => {
  if (pending) return settle();
  const top = open[open.length - 1];
  if (!top || history.state?.dialog === top.id) return;
  if (top.dismissable) top.close();
  else mark(top);
});

export function trackDialog(entry) {
  entry.id = nextId++;
  open.push(entry);
  if (!afterDialog(() => open.includes(entry) && mark(entry))) mark(entry);
  return () => untrack(entry);
}

export function afterDialog(action) {
  if (!pending) return false;
  queued.push(action);
  return true;
}

function mark(entry) {
  history.pushState({ ...history.state, dialog: entry.id }, "");
}

function untrack(entry) {
  open.splice(open.indexOf(entry), 1);
  if (history.state?.dialog !== entry.id) return;
  pending = true;
  history.back();
}

function settle() {
  pending = false;
  queued.splice(0).forEach((action) => action());
}
