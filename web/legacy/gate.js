(() => {
  const HOME = "https://polilexico.com";
  const PROOF = "/google1cd04ed3ea55abb1.html";
  const OWN_PROOF = "/version.json";
  const PENDING = "respaldo-pendiente";
  const MARK = "#respaldo";
  const CRAWLER = /bot|crawl|spider|slurp|inspection|lighthouse|pagespeed|google-read|facebookexternalhit|preview/i;
  const FAILURES = 3;
  const MOST_TRIES = 6;
  const PAUSE_MS = 700;
  const SLOW_MS = 12000;
  const { page } = document.currentScript.dataset;

  if (CRAWLER.test(navigator.userAgent) || !navigator.onLine) goHome();
  else holdRefresh(), setTimeout(offer, SLOW_MS), choose();

  function holdRefresh() {
    document.write("<template>");
  }

  async function choose() {
    let failures = 0;
    for (let tries = 0; tries < MOST_TRIES && failures < FAILURES; tries++) {
      if (tries) await new Promise((r) => setTimeout(r, PAUSE_MS));
      if (await answers(HOME + PROOF, "google-site-verification")) return goHome();
      failures = (await answers(OWN_PROOF, "version")) ? failures + 1 : 0;
    }
    if (failures < FAILURES) goHome();
    else openHere();
  }

  function answers(url, proof) {
    return fetch(url, { cache: "no-store" }).then(async (r) => r.ok && (await r.text()).includes(proof)).catch(() => false);
  }

  function goHome() {
    const mark = page === "/juego.html" && location.pathname === "/" && takePending() ? MARK : "";
    location.replace(HOME + location.pathname + location.search + (mark ? mark + location.hash.slice(1) : location.hash));
  }

  function takePending() {
    try {
      const pending = localStorage.getItem(PENDING);
      localStorage.removeItem(PENDING);
      return pending;
    } catch {
      return null;
    }
  }

  function openHere() {
    try {
      localStorage.setItem(PENDING, "1");
    } finally {
      location.replace(`${page}?desde=${Date.now()}${location.hash}`);
    }
  }

  function offer() {
    const button = document.getElementById("here");
    button.hidden = false;
    button.onclick = openHere;
  }
})();
