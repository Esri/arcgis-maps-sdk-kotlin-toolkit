# Developer Setup

Requirements: 

* [Android Studio](https://developer.android.com/studio)
* [Android SDK Platform 37](https://developer.android.com/studio/intro/update#sdk-manager)
* [JDK 17](https://adoptium.net/temurin/releases/)

and an internet connection to download dependencies expressed in gradle.

For production use, [API Key authentication](https://developers.arcgis.com/documentation/security-and-authentication/api-key-authentication/) or [user authentication](https://developers.arcgis.com/documentation/security-and-authentication/user-authentication/) is required to access the ArcGIS location services provided by the ArcGIS Maps SDK for Kotlin toolkit components. Sign up for an ArcGIS account [here](https://developers.arcgis.com/kotlin/get-started/#1-sign-up-for-an-account).

### Get Started

Clone this project from GitHub and open it in Android Studio. Choose any microapp, then build and
run it on a device or in an emulator.

### Package structure
The top level folder structure looks like this
<pre>
arcgis-maps-sdk-kotlin-toolkit
├── bom
├── build
├── doc
├── gradle
├── microapps
├── template
└── toolkit
</pre>

The actual toolkit components are releasable libraries whose modules can be found in the `toolkit` folder.

<pre>
toolkit
├── ar
├── authentication
├── basemapgallery
├── bookmarks
├── buildingexplorer
├── compass
├── featureforms
├── geoview-compose
├── indoors
├── legend
├── offline
├── popup
├── scalebar
└── utilitynetworks
</pre>

These libraries have package names like `com.arcgismaps.toolkit.authentication`. The root `template/` directory is not a Gradle module.

The `microapps` folder contains example apps for the toolkit components and composable GeoViews:

<pre>
microapps
├── ArFlyoverApp
├── ArTabletopApp
├── ArWorldScaleApp
├── AuthenticationApp
├── BasemapGalleryApp
├── BuildingExplorerApp
├── CalloutApp
├── CompassApp
├── FeatureFormsApp
├── FloorFilterApp
├── LegendApp
├── LocalSceneViewApp
├── MapViewGeometryEditorApp
├── MapViewIdentifyApp
├── MapViewInsetsApp
├── MapViewLocationDisplayApp
├── MapViewSetViewpointApp
├── OfflineMapAreasApp
├── OverviewMapApp
├── PopupApp
├── ScalebarApp
├── SceneViewAnalysisOverlayApp
├── SceneViewCameraControllerApp
├── SceneViewLightingOptionsApp
├── SceneViewSetViewpointApp
└── UtilityNetworkTraceApp
</pre>

The apps have package names such as `com.arcgismaps.toolkit.featureformsapp`. The folder also
contains `MicroappsLib`, a shared library, and `TemplateApp`, which is used to bootstrap new
microapps.

### Creating new toolkit components

Run `./new-component-starter.sh` with Bash 4 or newer. Enter the component name when prompted
and choose whether to create a microapp. Gradle discovers the generated modules on the next sync.
All components under `toolkit/` are publishable; the starter no longer accepts `-d`.
