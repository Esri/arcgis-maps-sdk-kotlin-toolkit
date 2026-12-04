# Maestro viewpoint persistence test

Implements TC 1.1 through TC 1.7 from the
[manual test steps](https://devtopia.esri.com/runtime/kotlin/blob/main/doc/testing/viewpoint_persistence_manual_test_steps.md).
Uses local Maestro CLI 2.13.0; no cloud upload or AI assertions are needed.

## Run

Install `ViewpointPersistenceTestsApp` on an Android emulator with working
basemap access. Confirm the map renders before running the tests. TC 1.2–1.7
need the current test app, which exposes a center-region selector for Maestro.
From the repository root, build and install it with:

```bash
./gradlew :viewpoint-persistence-tests-app:installDebug
```

The flows do not build the app or clear its data. To run TC 1.1:

```bash
export PATH="$HOME/.maestro/bin:$PATH"
export MAESTRO_CLI_NO_ANALYTICS=1
export MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

maestro test --device emulator-5554 \
  --test-output-dir microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-1 \
  --format junit \
  --output microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-1.xml \
  microapps/ViewpointPersistenceTestsApp/maestro/tc1-1-no-viewpoint-persistence.yaml
```

Replace the device ID if necessary. Screenshots, logs, and comparison failures
are saved in timestamped flow bundles under the output directory. Generated
files are inside the ignored `build` directory.

## TC 1.1: No viewpoint persistence

1. Open the single-map test and select `None`.
2. Capture the initial map in landscape as a same-run reference.
3. Rotate to portrait and pan horizontally within the world view, without
   crossing the dateline.
4. Rotate to landscape and compare the map against the initial reference.
5. Restore portrait orientation through `onFlowComplete`, including on failure.

The reference and final capture have identical landscape dimensions; only the
`MapView` is compared, excluding system bars and the persistence selector.
The flow also captures the initial and navigated portrait maps for inspection.
There is no checked-in baseline to regenerate.

The comparison requires a 90% match. The developer-license watermark moves
independently of the map; a 99% threshold rejected a correctly restored
viewpoint with a 92.84% match. This is a coarse visual lifecycle check, not an
exact assertion of geographic coordinates or scale, and does not detect
basemap changes between runs. `waitForAnimationToEnd` waits for visual
stability, not the SDK's draw-completion event; blank or unloaded maps must not
be accepted as valid references.

### Negative control

To verify that the screenshot assertion detects a retained, panned viewpoint,
run the same flow with persistence enabled:

```bash
maestro test --device emulator-5554 \
  -e TEST_PERSISTENCE=ByCenterAndScale \
  --test-output-dir microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-1-negative-control \
  --format junit \
  --output microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-1-negative-control.xml \
  microapps/ViewpointPersistenceTestsApp/maestro/tc1-1-no-viewpoint-persistence.yaml
```

This command **must fail at the final screenshot assertion**, not at setup or
navigation. On the prepared emulator it matched only 55.71%, below the 90%
threshold. This control also verifies that the swipe changes the viewpoint.

## TC 1.2: Center and scale persistence

Run from the repository root:

```bash
maestro test --device emulator-5554 --test-output-dir microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-2 microapps/ViewpointPersistenceTestsApp/maestro/tc1-2-center-and-scale-persistence.yaml
```

The flow selects `ByCenterAndScale`, captures the initial portrait map center,
and pans without crossing the dateline. It captures the panned center as the
reference, then checks it after rotation to landscape and again after returning
to portrait. Each screenshot assertion requires a 90% match. The flow restores
portrait orientation on completion, including failure.

The test app exposes an invisible, non-interactive center region up to 160 dp
square. Maestro crops to this region so that the images have equal dimensions
even though the square map itself is smaller in landscape. The region must fit
at the same size in both orientations. Inspect the screenshots under the
timestamped output folder to confirm the map rendered and the pan moved it.
As with TC 1.1, the visual check allows rendering differences and does not
measure exact geographic coordinates or scale.

### Negative control

To confirm the landscape assertion rejects a reset viewpoint, run:

```bash
maestro test --device emulator-5554 -e TEST_PERSISTENCE=None --test-output-dir microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-2-negative-control microapps/ViewpointPersistenceTestsApp/maestro/tc1-2-center-and-scale-persistence.yaml
```

It **must fail at the landscape screenshot assertion**, not during setup or
navigation. On the prepared emulator the match was 40.97%, below the 90%
threshold.

## TC 1.3–1.7

Run one flow from the repository root, for example TC 1.3:

```bash
maestro test --device emulator-5554 --test-output-dir microapps/ViewpointPersistenceTestsApp/build/maestro/tc1-3 microapps/ViewpointPersistenceTestsApp/maestro/tc1-3-bounding-geometry-persistence.yaml
```

The other flow files are:

| Test | Flow | Scenario |
| --- | --- | --- |
| 1.4 | `tc1-4-nonzero-frame-center-and-scale.yaml` | Pan east across the antimeridian three times, then check center and scale. |
| 1.5 | `tc1-5-nonzero-frame-bounding-geometry.yaml` | Pan east across the antimeridian three times, then check bounds. |
| 1.6 | `tc1-6-bounding-geometry-across-dateline.yaml` | Pan until the visible bounds straddle the antimeridian, then check bounds. |
| 1.7 | `tc1-7-map-initial-viewpoint.yaml` | Pan away from the map's explicit initial viewpoint, then check center and scale. |

Each flow verifies the landscape and subsequent portrait viewpoints against
the panned portrait viewpoint. TC 1.3, 1.5 and 1.6 select **Use fixed map size**
in the test app to make the square MapView 180 dp on each side in both
orientations. This keeps the usable map area the same; a merely square but
resizing MapView had slightly different usable aspect ratios on the emulator.

The app's `map-center-comparison` semantics expose the current center, scale,
and bounding extent to Maestro. The flows use those values to verify movement,
the dateline scenarios, and viewpoint persistence. The scripts explicitly
require Web Mercator; they use unnormalized coordinates so a shift to a
different world frame is not mistaken for the same viewpoint. The three
antimeridians east of frame zero are at approximately 20.0, 60.1, and
100.2 million Web Mercator meters.

TC 1.4 waits up to 30 seconds for viewpoint data after launch and each
rotation before reading it; animation settling alone does not guarantee that
the map has reported its viewpoint.

For numeric comparisons, center and bounding-center differences and
bounding-width/height differences must each be no more than 0.1% of the
larger original bounding dimension. Relative scale differences must be no
more than 0.1%. The flows also compare screenshots: TC 1.4 and 1.7 use the
center-region crop and a 90% threshold; TC 1.3, 1.5 and 1.6 compare the
fixed-size MapView and use 85%. The lower threshold allows the moving
developer-license watermark; the coordinate checks remain independent of it.
Screenshot checks still require an actually rendered basemap.

For a negative control, add `-e TEST_PERSISTENCE=None` to any of these flow
commands. It should fail at the first **landscape persistence** assertion, not
during setup or navigation. All five controls were checked on the prepared
emulator.
