const text = maestro.copiedText;
if (!text || !text.startsWith("viewpoint:")) {
  throw new Error("Map viewpoint is unavailable: " + text);
}

const parts = text.substring("viewpoint:".length).split(",");
const fields = parts.map(Number);
if (parts.some(value => value.trim() === "") ||
    fields.length !== 8 || fields.some(value => !Number.isFinite(value))) {
  throw new Error("Invalid map viewpoint: " + text);
}

const [x, y, scale, xMin, yMin, xMax, yMax, wkid] = fields;
if (![3857, 102100, 102113].includes(wkid) || scale <= 0 ||
    xMin >= xMax || yMin >= yMax) {
  throw new Error("Expected a valid Web Mercator map viewpoint: " + text);
}

output.current = { x, y, scale, xMin, yMin, xMax, yMax };
console.log("Map viewpoint: " + text);
