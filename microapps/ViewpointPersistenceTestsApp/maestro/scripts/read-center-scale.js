const text = maestro.copiedText;
if (!text || !text.startsWith("center-scale:")) {
  throw new Error("Local scene center and scale are unavailable: " + text);
}
const parts = text.substring("center-scale:".length).split(",");
const fields = parts.map(Number);
if (parts.length !== 4 || parts.some(value => value.trim() === "") ||
    fields.some(value => !Number.isFinite(value))) {
  throw new Error("Invalid local scene center and scale: " + text);
}
const [x, y, scale, wkid] = fields;
if (![3857, 102100, 102113].includes(wkid) || scale <= 0) {
  throw new Error("Expected a valid Web Mercator center and scale: " + text);
}
output.currentCenterScale = { x, y, scale, wkid };
console.log("Local scene center and scale: " + text);
