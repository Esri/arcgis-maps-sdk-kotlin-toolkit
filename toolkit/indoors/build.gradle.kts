plugins {
    alias(libs.plugins.arcgismaps.kotlin.toolkit)
}

android {
    namespace = "com.arcgismaps.toolkit.indoors"
}

apiValidation {
    ignoredClasses.add("com.arcgismaps.toolkit.featureforms.BuildConfig")
    // todo: remove when this is resolved https://github.com/Kotlin/binary-compatibility-validator/issues/74
    // compose compiler generates public singletons for internal compose functions. this may be resolved in the compose
    // compiler.
    val composableSingletons = listOf(
        "com.arcgismaps.toolkit.indoors.ComposableSingletons\$SiteAndFacilitySelectorKt"
    )

    ignoredClasses.addAll(composableSingletons)
}


dependencies {
    implementation(libs.bundles.icons)
    implementation(libs.androidx.lifecycle.runtime.compose)
    androidTestImplementation(project(":geoview-compose"))
    androidTestImplementation(project(":microapps-lib"))
}
