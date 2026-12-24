import { h } from "../dom.js";
import { brand } from "../parts.js";
import { account } from "../online/api.js";
import { messagesButton } from "../online/messages.js";
import { drawerItems } from "./drawer.js";
import { sideTabs } from "./tabs.js";
import { DOWNLOAD_URL } from "./download.js";
import { onlineChip } from "./home.js";

let actions = { owner: undefined, el: null };

export function deskSide(current) {
  return [h("aside.home-side.section-side", {}, h("div.drawer-brand", {}, brand()), h("nav.home-drawer", { "aria-label": "Menú" }, sideMenu(current))), deskActions()];
}

export function sideMenu(current = null) {
  const [home, ...rest] = drawerItems();
  return [home, sideTabs(current), h("a.drawer-item.drawer-download.side-download", { href: DOWNLOAD_URL }, "Descargar APK"), h("hr.drawer-rule"), rest];
}

function deskActions() {
  const owner = account()?.name ?? null;
  if (actions.owner !== owner) actions = { owner, el: h("div.row.head-actions.desk-actions", {}, owner ? messagesButton().el : null, onlineChip().el) };
  return actions.el;
}
