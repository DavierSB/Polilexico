import { settle } from "./transfer/arrival.js";

settle().catch(() => false).then((leaving) => leaving || import("./main.js"));
