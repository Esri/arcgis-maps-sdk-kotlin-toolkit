const expected = output.expectedCamera;
const actual = output.currentCamera;
if (!expected || !actual) {
  throw new Error("Expected and current cameras are required");
}
if (expected.wkid !== actual.wkid) {
  throw new Error("Camera spatial references differ: " + expected.wkid + ", " + actual.wkid);
}
const angleDifference = (a, b) => Math.abs(((a - b + 540) % 360) - 180);
const positionTolerance = expected.wkid === 4326 ? 0.00005 : 5;
const xDifference = expected.wkid === 4326
  ? angleDifference(actual.x, expected.x)
  : Math.abs(actual.x - expected.x);
const yDifference = Math.abs(actual.y - expected.y);
const zDifference = Math.abs(actual.z - expected.z);
const headingDifference = angleDifference(actual.heading, expected.heading);
const pitchDifference = angleDifference(actual.pitch, expected.pitch);
const rollDifference = angleDifference(actual.roll, expected.roll);
output.cameraMatches = xDifference <= positionTolerance &&
  yDifference <= positionTolerance &&
  zDifference <= Math.max(2, Math.abs(expected.z) * 0.0001) &&
  headingDifference <= 0.1 && pitchDifference <= 0.1 && rollDifference <= 0.1;
console.log("Camera position deltas: " + xDifference + ", " + yDifference + ", " + zDifference +
  "; orientation deltas: " + headingDifference + ", " + pitchDifference + ", " + rollDifference);
