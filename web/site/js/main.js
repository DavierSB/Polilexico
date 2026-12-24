import { apply } from "./theme.js";
import { ensureFlags } from "./flags.js";
import { startEngine } from "./engine.js";
import { start } from "./router.js";
import { homeScreen } from "./screens/home.js";
import { classicSetupScreen } from "./classic/setup.js";
import { classicGameScreen } from "./classic/screen.js";
import { accountScreen } from "./online/account.js";
import { lobbyScreen } from "./online/lobby.js";
import { seekScreen } from "./online/seek.js";
import { onlineGameScreen } from "./online/game.js";
import { newDuplicateScreen } from "./online/newDuplicate.js";
import { duplicateRoomScreen } from "./online/duplicateRoom.js";
import { profileScreen } from "./online/profile.js";
import { menuScreen } from "./screens/menu.js";
import { peopleScreen } from "./screens/people.js";
import { minigamesScreen } from "./screens/minigames.js";
import { tournamentsScreen } from "./screens/tournaments.js";
import { gamesScreen } from "./screens/games.js";
import { tournamentScreen } from "./online/tournament.js";
import { tourGameScreen } from "./online/tourGame.js";
import { duplicateSetupScreen } from "./duplicate/setup.js";
import { duplicateGameScreen } from "./duplicate/screen.js";
import { poliSetupScreen } from "./duplicate/poliSetup.js";
import { sprintSetupScreen } from "./sprint/setup.js";
import { sprintGameScreen } from "./sprint/screen.js";
import { endgameSetupScreen } from "./classic/endgame.js";
import { recallSetupScreen } from "./recall/setup.js";
import { recallGameScreen } from "./recall/screen.js";
import { anagramSetupScreen } from "./anagram/setup.js";
import { anagramGameScreen } from "./anagram/screen.js";
import { anagrammerScreen } from "./study/anagrammer.js";
import { analyzerScreen } from "./study/analyzer.js";
import { dictionaryScreen } from "./study/word.js";
import { listsMenuScreen, catalogScreen, listScreen, studyScreen, unfinishedScreen, completedScreen } from "./study/listScreens.js";
import { testScreen } from "./study/test.js";
import { createListScreen } from "./study/create.js";
import { finishedScreen } from "./games/list.js";
import { statsScreen } from "./games/stats.js";
import { inProgressScreen } from "./games/inProgress.js";
import { reviewScreen, positionReviewScreen, recordGameScreen } from "./games/review.js";
import { READY_ROUTES } from "./screens/menu.js";
import { offerDownload } from "./screens/download.js";
import { watchMessages } from "./online/messages.js";
import { watchTitles } from "./titleFit.js";
import { watchHeadChip } from "./headChip.js";
import { watchMoves } from "./online/moveBanner.js";
import { watchInvites } from "./online/invites.js";
import { watchTourPopups } from "./online/tourPopup.js";
import { watchRemoteAsks } from "./online/remoteAsks.js";
import { watchRejoin } from "./online/rejoin.js";

apply();
ensureFlags();
["sprint", "finales", "recuerdas", "anagrama", "anagramador", "analizador", "listas", "diccionario", "polidupli"].forEach((r) => READY_ROUTES.add(r));

start({
  "": homeScreen,
  clasica: classicSetupScreen,
  partida: classicGameScreen,
  "en-linea": lobbyScreen,
  cuenta: accountScreen,
  buscar: seekScreen,
  sala: onlineGameScreen,
  "crear-duplicada": newDuplicateScreen,
  "sala-duplicada": duplicateRoomScreen,
  perfil: profileScreen,
  duplicada: duplicateSetupScreen,
  "duplicada-partida": duplicateGameScreen,
  polidupli: poliSetupScreen,
  sprint: sprintSetupScreen,
  "sprint-partida": sprintGameScreen,
  finales: endgameSetupScreen,
  recuerdas: recallSetupScreen,
  "recuerdas-partida": recallGameScreen,
  anagrama: anagramSetupScreen,
  "anagrama-partida": anagramGameScreen,
  anagramador: anagrammerScreen,
  analizador: analyzerScreen,
  diccionario: dictionaryScreen,
  listas: listsMenuScreen,
  "listas-catalogo": catalogScreen,
  lista: listScreen,
  "lista-estudio": studyScreen,
  "lista-evaluar": testScreen,
  "crear-lista": createListScreen,
  "estudios-medias": unfinishedScreen,
  "estudios-culminados": completedScreen,
  terminadas: finishedScreen,
  "en-curso": inProgressScreen,
  estadisticas: statsScreen,
  "partida-revision": reviewScreen,
  "partida-record": recordGameScreen,
  "analisis-posicion": positionReviewScreen,
  minijuegos: minigamesScreen,
  personas: peopleScreen,
  torneos: tournamentsScreen,
  torneo: tournamentScreen,
  "partida-torneo": tourGameScreen,
  partidas: gamesScreen,
  estudiar: menuScreen("estudiar"),
});

watchTitles();
watchHeadChip();
watchMessages();
watchMoves();
watchInvites();
watchTourPopups();
watchRemoteAsks();
watchRejoin();
offerDownload();
screen.orientation?.lock?.("portrait").catch(() => {});
whenLoaded(() => setTimeout(startEngine, 300));
navigator.serviceWorker?.register("sw.js").catch(() => {});

function whenLoaded(action) {
  if (document.readyState === "complete") return action();
  window.addEventListener("load", action);
}
