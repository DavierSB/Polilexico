import { Link } from "./link.js";
import { RemoteSession } from "./remote.js";
import { readTable } from "./table.js";
import { load, save } from "../store.js";
import { involvedDialog } from "./involved.js";
import { recordChat } from "./chatLog.js";
import { keepTextRecord } from "../records.js";
import { setting } from "../settings.js";
import { toast } from "../dialogs.js";

const NOTICE_MS = 5000;
const CHAT_SIZE = 60;
const LINGER_MS = 15000;
export const ADJOURNED = "Partida aplazada.";
export const GAME_GONE = "La partida ya no está disponible.";

const EMPTY_LOBBY = { seeks: [], invites: [], people: [], games: [], adjourned: [], live: [] };
const MOVES_SIZE = 10;
const POPUP_KINDS = ["started", "ending", "final", "removed"];

class OnlineClient {
  constructor() {
    this.listeners = new Set();
    this.link = null;
    this.users = 0;
    this.queued = [];
    this.inbox = [];
    this.moves = [];
    this.lastTo = null;
    this.declined = new Set();
    this.resumeAsk = null;
    this.reset();
  }

  reset() {
    this.status = "Conectando…";
    this.connected = false;
    this.refused = null;
    this.lobby = EMPTY_LOBBY;
    this.forgetRoom();
  }

  forgetRoom() {
    this.adjournAsk = this.adjournAsk?.code && this.adjournAsk.code !== this.room?.id ? this.adjournAsk : null;
    this.session?.close();
    this.session = null;
    this.table = null;
    this.record = null;
    this.room = null;
    this.resuming = null;
    this.rejoining = false;
    this.notice = null;
    this.ended = null;
    this.rivalOnline = true;
    this.rivalAwaySince = null;
    this.rivalElsewhere = false;
    this.watchers = [];
    this.chat = [];
  }

  subscribe(fn) {
    this.listeners.add(fn);
    fn(this);
    return () => this.listeners.delete(fn);
  }

  changed() {
    this.listeners.forEach((fn) => fn(this));
  }

  acquire() {
    this.users++;
    clearTimeout(this.lingering);
    if (!this.link) this.connect();
  }

  release() {
    this.users--;
    if (this.users <= 0) this.lingering = setTimeout(() => this.disconnectIfIdle(), LINGER_MS);
  }

  connect() {
    this.refused = null;
    this.link = new Link((e) => this.handle(e), (s) => this.linkStatus(s));
    this.link.open();
  }

  disconnectIfIdle() {
    if (this.users > 0 || this.seated() || this.hasLive()) return;
    this.shutDown();
  }

  shutDown() {
    this.link?.close();
    this.link = null;
    this.queued = [];
    this.forgetRoom();
    this.reset();
    this.changed();
  }

  linkStatus(text) {
    this.status = text;
    if (text) this.connected = false;
    this.changed();
  }

  send(message) {
    return this.link?.send(message) ?? false;
  }

  sendWhenOnline(message) {
    if (this.connected && this.link?.sendSure(message)) return;
    this.enqueue(message);
  }

  enqueue(message) {
    const text = JSON.stringify(message);
    this.queued = [...this.queued.filter((m) => JSON.stringify(m) !== text), message];
  }

  seated() {
    return this.room && !this.room.watching && !this.finished() && !this.ended;
  }

  inTimedGame() {
    return !!this.seated() && this.room.timed;
  }

  hasLive() {
    return this.lobby.live.some((g) => !g.result);
  }

  finished() {
    return !!this.session?.state?.result || this.table?.phase === "finished";
  }

  publish(proposal) {
    this.ended = null;
    if (proposal.duplicate) this.forgetRoom();
    this.sendWhenOnline({ t: "create", ...proposalFields(proposal) });
  }

  startSeek(seek) {
    this.forgetRoom();
    this.roomAction("start", seek.id);
  }

  ready() {
    this.sendWhenOnline({ t: "ready" });
  }

  dismissOffer() {
    this.offer = null;
    this.changed();
  }

  challenge(person, proposal) {
    this.ended = null;
    this.sendWhenOnline({ t: "challenge", name: person.name, country: person.country, ...proposalFields(proposal) });
  }

  seen(id) {
    this.roomAction("seen", id);
  }

  roomAction(t, code) {
    this.sendWhenOnline({ t, code });
  }

  accept(seek) {
    this.forgetRoom();
    this.roomAction("join", seek.id);
  }

  watch(gameId) {
    this.forgetRoom();
    this.roomAction("watch", gameId);
  }

  resumeAdjourned(id) {
    this.forgetRoom();
    this.resuming = id;
    this.roomAction("resume", id);
  }

  askResume(game) {
    this.roomAction("resume", game.id);
    toast(`Solicitud enviada a ${game.opponent}.`);
  }

  answerResume(accept) {
    const ask = this.resumeAsk;
    if (!ask) return;
    this.resumeAsk = null;
    if (accept) this.forgetRoom();
    this.send({ t: "resumeReply", code: ask.code, accept });
    this.changed();
  }

  reopen(id) {
    this.forgetRoom();
    this.parked = null;
    this.roomAction("join", id);
  }

  isLive(code) {
    return this.lobby.live.some((g) => g.id === code) || this.moves.some((m) => m.code === code && m.live);
  }

  leave() {
    if (!this.ended) this.send({ t: "leave" });
    this.forgetRoom();
    this.changed();
  }

  park() {
    this.send({ t: "park" });
    this.forgetRoom();
    this.changed();
  }

  heardMove(e) {
    if (e.live && e.code === this.room?.id) return;
    if (!e.live && this.inTimedGame()) return;
    this.moves = [...this.moves.filter((m) => m.code !== e.code), { ...e, at: Date.now() }].slice(-MOVES_SIZE);
  }

  closeMoves() {
    this.moves = [];
    this.changed();
  }

  move(input) {
    if (!this.send({ t: "move", input })) this.flash("Sin conexión: la jugada no se envió.");
    return null;
  }

  sayInRoom(text) {
    if (this.send({ t: "chat", text })) this.heard({ from: "", text, mine: true, room: true });
  }

  tell(person, text) {
    this.lastTo = { name: person.name, country: person.country };
    if (this.send({ t: "tell", name: person.name, country: person.country, text })) this.heard({ from: person.name, country: person.country, text, mine: true, private: true });
  }

  adjourn() {
    this.send({ t: "adjourn" });
  }

  answerAdjourn(accept) {
    const code = this.adjournAsk?.code ?? "";
    this.adjournAsk = null;
    this.send({ t: "adjournReply", code, accept });
    this.changed();
  }

  flash(text) {
    this.notice = text;
    clearTimeout(this.noticeTimer);
    this.noticeTimer = setTimeout(() => {
      if (this.notice === text) this.notice = null;
      this.changed();
    }, NOTICE_MS);
    this.changed();
  }

  heard(line) {
    const entry = { ...line, at: Date.now() };
    this.chat = [...this.chat, entry].slice(-CHAT_SIZE);
    recordChat(entry);
    if ((entry.private || entry.room) && !entry.mine) this.inbox = [...this.inbox, entry];
    this.changed();
  }

  closeChat() {
    this.inbox = [];
    this.changed();
  }

  ignoringAll() {
    return load("ignoreAll", false);
  }

  ignoreAll(on) {
    save("ignoreAll", on);
    if (on) this.inbox = [];
    this.changed();
  }

  heardLobby(e) {
    const at = Date.now();
    const live = (e.liveSeats ?? []).map((g) => ({ ...g, at }));
    this.lobby = { seeks: e.seeks ?? [], invites: e.invites ?? [], people: e.people ?? [], games: e.games ?? [], adjourned: e.adjourned ?? [], live };
    if (this.awaitingRoom && this.seated()) this.ended = GAME_GONE;
    this.awaitingRoom = false;
    if (setting("noChallenges")) this.refuseInvites();
  }

  refuseInvites() {
    this.lobby.invites.filter((s) => !s.resume && s.mode !== "duplicate" && !this.declined.has(s.id)).forEach((s) => {
      this.declined.add(s.id);
      this.roomAction("decline", s.id);
    });
  }

  async handle(e) {
    if (e.t === "pong") return;
    const handler = HANDLERS[e.t];
    if (handler) await handler(this, e);
    this.changed();
  }

  welcomed() {
    this.refused = null;
    this.connected = true;
    this.awaitingRoom = true;
    if (this.room?.watching) this.send({ t: "watch", code: this.room.id });
    const due = [...(this.link?.takeUnconfirmed() ?? []), ...this.queued.splice(0)];
    new Map(due.map((m) => [JSON.stringify(m), m])).forEach((m) => this.sendWhenOnline(m));
  }

  seatedIn(e) {
    const back = this.awaitingRoom && !e.watching;
    this.awaitingRoom = false;
    const adjournedId = this.resuming ?? (this.room?.id === e.code ? this.room.adjournedId : null);
    if (this.room?.id !== e.code) this.forgetRoom();
    this.room = { id: e.code, duplicate: e.mode === "duplicate", me: e.name, host: e.host, players: e.players ?? [], first: !!e.first, watching: !!e.watching, timed: !e.untimed, deadlineMs: e.deadlineMs ?? 0, hostAway: !!e.hostAway, adjournedId };
    if (this.ended === GAME_GONE) this.ended = null;
    if (back) this.rejoining = true;
  }

  mirror(e) {
    if (!this.room) return;
    if (this.session) this.session.finalMs = e.finalMs ?? 0;
    if (this.session) return this.session.state?.result ? null : this.session.replace(e.save);
    this.session = new RemoteSession(e.save, { guest: !e.first, watching: this.room.watching, remote: this, finalMs: e.finalMs });
  }

  closed(reason) {
    this.ended = reason || "La sala se cerró.";
    if (reason === ADJOURNED) this.forgetRoom();
  }

  resign() {
    this.leave();
  }

  ignored() {
    return load("ignored", []);
  }

  ignore(person) {
    save("ignored", [...this.ignored(), key(person)]);
    this.chat = this.chat.filter((l) => !(l.private && key({ name: l.from, country: l.country }) === key(person)));
    this.inbox = this.inbox.filter((l) => key({ name: l.from, country: l.country }) !== key(person));
    this.changed();
  }
}

const HANDLERS = {
  welcome: (c) => c.welcomed(),
  refused: (c, e) => {
    c.refused = e.reason;
    c.link?.close();
    c.link = null;
    c.connected = false;
  },
  error: (c, e) => (c.room ? c.flash(e.reason) : ((c.resuming = null), (c.ended = e.reason))),
  lobby: (c, e) => c.heardLobby(e),
  room: (c, e) => c.seatedIn(e),
  state: (c, e) => c.mirror(e),
  rejected: (c, e) => c.flash(e.reason),
  rival: (c, e) => {
    c.rivalOnline = !!e.online;
    c.rivalElsewhere = !!e.online && !!e.elsewhere;
    c.rivalAwaySince = e.online ? null : Date.now() - (e.awayMs ?? 0);
  },
  adjournAsk: (c, e) => (c.adjournAsk = { name: e.name, code: e.code ?? "" }),
  resumeAsk: (c, e) => (c.resumeAsk = { name: e.name, country: e.country ?? "", code: e.code }),
  resumeReply: (c, e) => toast(`${e.name} no quiere retomar ahora.`),
  closed: (c, e) => c.closed(e.reason),
  chat: (c, e) => !c.ignoringAll() && c.heard({ from: e.name, text: e.text, room: true }),
  tell: (c, e) => !c.ignoringAll() && !c.ignored().includes(key(e)) && c.heard({ from: e.name, country: e.country, text: e.text, private: true }),
  watchers: (c, e) => (c.watchers = e.people ?? []),
  table: (c, e) => c.room && (c.table = readTable(e.view, c.room.watching ? "" : c.room.me)),
  record: (c, e) => c.room && (c.record ??= keepTextRecord(e.record, e.gcg, true, c.room.watching).catch(() => null)),
  duplicateOffer: (c, e) => (c.offer = e.code),
  involved: () => involvedDialog(),
  corrMove: (c, e) => c.heardMove(e),
  tourNotice: (c, e) => tourNotice(c, e),
};

function tourNotice(c, e) {
  c.tourTick = (c.tourTick ?? 0) + 1;
  if (POPUP_KINDS.includes(e.kind)) c.tourPopups = [...(c.tourPopups ?? []), e];
  else toast(e.text);
}

function key(p) {
  return (p.name ?? "").toLowerCase() + "|" + (p.country ?? "");
}

function proposalFields(p) {
  if (p.duplicate) return { mode: "duplicate", turnMs: p.turnMs, rounds: p.rounds, live: p.live };
  return { mode: "classic", timeMs: p.timeMs, overtimeMs: p.overtimeMs, void: !p.single, untimed: !p.timed, deadlineMs: p.timed ? 0 : p.deadlineMs };
}

export const online = new OnlineClient();
