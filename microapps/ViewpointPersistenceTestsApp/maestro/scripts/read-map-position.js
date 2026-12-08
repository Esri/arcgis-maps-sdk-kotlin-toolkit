const text = maestro.copiedText;
if (!text || !text.startsWith("position:")) {
  throw new Error("Map position is unavailable: " + text);
}
const parts = text.substring("position:".length).split(",");
const fields = parts.map(Number);
if (parts.some(value => value.trim() === "") ||
    fields.length !== 5 || fields.some(value => !Number.isFinite(value))) {
  throw new Error("Invalid map position: " + text);
}
const [x, y, resolution, density, wkid] = fields;
if (![3857, 102100, 102113].includes(wkid) || resolution <= 0 || density <= 0) {
  throw new Error("Expected a valid Web Mercator map position: " + text);
}
output.current = { x, y, resolution, density };
console.log("Map position: " + text);
