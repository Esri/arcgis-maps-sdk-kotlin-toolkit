# Toolkit Build Logic

The included `convention` build contains the Toolkit's project convention plugins. The plugins
are implemented in Kotlin under one package root,
`com.esri.arcgismaps.kotlin.build_logic.convention`, with subpackages for Android, Toolkit
components, microapps, publication, documentation, and shared extensions.

## Project conventions

| Plugin | Applied to | Owns |
| --- | --- | --- |
| `arcgismaps.kotlin.toolkit.component` | Toolkit components and the root starter template | Android library and Compose setup, shared dependencies, test defaults, and API validation |
| `arcgismaps.kotlin.toolkit` | Publishable projects under `toolkit/` | Component conventions, strict explicit API, ArcGIS API dependency, and release publication |
| `microapp-convention-plugin` | Example applications under `microapps/` | Android application and Compose defaults, source/artifact component variants, and shared app dependencies |
| `arcgismaps.kotlin.bom.convention` | `:bom` | Java platform constraints derived from projects under `toolkit/` and Maven publication |
| `arcgismaps.kotlin.kdoc.convention` | `:kdoc` | Android compile setup, Dokka configuration, and documentation classpath |
| `arcgismaps.kotlin.jvm` | `:microapps-lib` | Kotlin toolchain and compiler settings shared by Android modules |

The Toolkit component convention owns dependencies common to every component: Compose BOM,
Compose/core bundles, Activity Compose, unit and Compose test bundles, and debug tooling.
Component build scripts declare only additional dependencies and project relationships specific
to that component. The component starter uses the same Android and dependency defaults but does
not apply the Toolkit publication or strict public API conventions.

The microapp convention owns the shared application dependencies and both source-project and
Maven-artifact component variants. Each application build script keeps its namespace,
application ID, selected Toolkit components, and dependencies unique to that app.

The convention build remains one included build: the plugins share the same catalog and
configuration, and there is no separate publication or lifecycle requirement for splitting them
into additional Gradle subprojects.
