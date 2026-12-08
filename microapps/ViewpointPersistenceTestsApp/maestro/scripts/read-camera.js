const text = maestro.copiedText;
if (!text || !text.startsWith("camera:")) {
  throw new Error("Scene camera is unavailable: " + text);
}
const parts = text.substring("camera:".length).split(",");
const fields = parts.map(Number);
if (parts.some(value => value.trim() === "") ||
    fields.length !== 7 || fields.some(value => !Number.isFinite(value))) {
  throw new Error("Invalid scene camera: " + text);
}
const [x, y, z, heading, pitch, roll, wkid] = fields;
if (![4326, 3857, 102100, 102113].includes(wkid)) {
  throw new Error("Unsupported camera spatial reference: " + text);
}
output.currentCamera = { x, y, z, heading, pitch, roll, wkid };
console.log("Scene camera: " + text);
