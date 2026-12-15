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
output.verticalBoundsMatch = Math.abs(boundingCenterX - expectedBoundingCenterX) <= positionTolerance &&
  Math.abs(actual.yMin - expected.yMin) <= positionTolerance &&
  Math.abs(actual.yMax - expected.yMax) <= positionTolerance;
output.horizontalBoundsMatch = Math.abs(boundingCenterY - expectedBoundingCenterY) <= positionTolerance &&
  Math.abs(actual.xMin - expected.xMin) <= positionTolerance &&
  Math.abs(actual.xMax - expected.xMax) <= positionTolerance;

console.log("Center deltas: " + centerDifferenceX + ", " + centerDifferenceY +
  "; relative scale delta: " + scaleDifference);
console.log("Bounds center deltas: " + Math.abs(boundingCenterX - expectedBoundingCenterX) +
  ", " + Math.abs(boundingCenterY - expectedBoundingCenterY) +
  "; width/height deltas: " + widthDifference + ", " + heightDifference);
