const OLD_SITE = "https://polilexico.github.io";
const NEW_SITE = "https://polilexico.com";

export const MAIN_AREA = { prefix: "lexico.", records: "lexico-records" };
export const FALLBACK_AREA = { prefix: "respaldo.", records: "respaldo-records" };

export const inFallback = globalThis.location?.origin === OLD_SITE;
export const area = inFallback ? FALLBACK_AREA : MAIN_AREA;
export const SITE = inFallback ? OLD_SITE : NEW_SITE;
