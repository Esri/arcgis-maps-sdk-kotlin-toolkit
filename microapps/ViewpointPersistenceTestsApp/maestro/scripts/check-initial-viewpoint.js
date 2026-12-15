const latitude = output.targetLatitude;
const longitude = output.targetLongitude;
if (!Number.isFinite(latitude) || !Number.isFinite(longitude) || !output.current) {
  throw new Error("Initial viewpoint target and current position are required");
}

const radius = 6378137;
const x = radius * longitude * Math.PI / 180;
const y = radius * Math.log(Math.tan(Math.PI / 4 + latitude * Math.PI / 360));
const current = output.current;
// Resolution is projected meters per physical pixel; scale uses 96 logical pixels per inch.
const expectedResolution = 170000 * 0.0254 / (96 * current.density);
output.initialMatches = Math.abs(current.x - x) <= 1000 &&
  Math.abs(current.y - y) <= 1000 &&
  Math.abs(current.resolution - expectedResolution) / expectedResolution <= 0.01;
console.log("Initial center deltas: " + (current.x - x) + ", " + (current.y - y) +
  "; resolution: " + current.resolution + "; expected: " + expectedResolution);
