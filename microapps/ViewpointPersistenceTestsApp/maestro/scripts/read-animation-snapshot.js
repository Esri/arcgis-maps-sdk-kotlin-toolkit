const text = maestro.copiedText;
if (!text || !text.startsWith("snapshot:")) {
  throw new Error("Animation snapshot is unavailable: " + text);
}
const parts = text.substring("snapshot:".length).split(",");
if (parts.length !== 5 || parts.slice(0, 4).some(value => value.trim() === "") ||
    !["true", "false"].includes(parts[4])) {
  throw new Error("Invalid animation snapshot: " + text);
}
const [x, y, scale, wkid] = parts.slice(0, 4).map(Number);
if (![x, y, scale, wkid].every(Number.isFinite) ||
    ![3857, 102100, 102113].includes(wkid) || scale <= 0) {
  throw new Error("Invalid Web Mercator animation snapshot: " + text);
}
output.animationSnapshot = { x, y, scale };
output.animationWasRunning = parts[4] === "true";
console.log("Saved animation snapshot: " + text);
