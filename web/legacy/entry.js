(() => {
  const FRESH_MS = 10 * 60 * 1000;
  const { address } = document.currentScript.dataset;
  const age = Date.now() - Number(new URLSearchParams(location.search).get("desde"));
  if (age >= 0 && age < FRESH_MS) history.replaceState(null, "", address + location.hash);
  else location.replace(address + location.hash);
})();
