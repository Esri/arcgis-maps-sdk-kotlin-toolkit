const expected = output.expected;
const actual = output.current;
if (!expected || !actual) {
  throw new Error("Expected and current viewpoints are required");
}

const width = expected.xMax - expected.xMin;
const height = expected.yMax - expected.yMin;
const positionTolerance = Math.max(width, height) * 0.001;
const centerDifferenceX = Math.abs(actual.x - expected.x);
const centerDifferenceY = Math.abs(actual.y - expected.y);
const scaleDifference = Math.abs(actual.scale - expected.scale) / expected.scale;
output.centerMatches = centerDifferenceX <= positionTolerance &&
  centerDifferenceY <= positionTolerance && scaleDifference <= 0.001;

const boundingCenterX = (actual.xMin + actual.xMax) / 2;
const expectedBoundingCenterX = (expected.xMin + expected.xMax) / 2;
const boundingCenterY = (actual.yMin + actual.yMax) / 2;
const expectedBoundingCenterY = (expected.yMin + expected.yMax) / 2;
const widthDifference = Math.abs((actual.xMax - actual.xMin) - width);
const heightDifference = Math.abs((actual.yMax - actual.yMin) - height);
output.boundsMatch = Math.abs(boundingCenterX - expectedBoundingCenterX) <= positionTolerance &&
  Math.abs(boundingCenterY - expectedBoundingCenterY) <= positionTolerance &&
  widthDifference <= positionTolerance && heightDifference <= positionTolerance;

console.log("Center deltas: " + centerDifferenceX + ", " + centerDifferenceY +
  "; relative scale delta: " + scaleDifference);
console.log("Bounds center deltas: " + Math.abs(boundingCenterX - expectedBoundingCenterX) +
  ", " + Math.abs(boundingCenterY - expectedBoundingCenterY) +
  "; width/height deltas: " + widthDifference + ", " + heightDifference);
