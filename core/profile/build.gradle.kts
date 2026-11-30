import com.codingfeline.buildkonfig.compiler.FieldSpec

plugins {
    alias(libs.plugins.blitzsplit.kotlin.multiplatform)
    alias(libs.plugins.blitzsplit.kotlin.multiplatform.watchos)
    alias(libs.plugins.buildkonfig)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:model"))
            implementation(project(":core:utils"))
            implementation(project(":core:settings"))
            // Why: OpenLegalPage opens the legal texts' screen.
            implementation(project(":core:navigation"))
            implementation(project(":core:provider:room"))
            implementation(project(":core:provider:supabase"))
            implementation(project(":core:provider:image"))
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(project(":core:profile:testing"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// Why: which stores list the phone app, for "Get the app" (page 14), from stores.properties (the root build reads it).
val appStoreId = project.property("appStoreId").toString()
require(appStoreId.all(Char::isDigit)) { "stores.properties: appStoreId is the App Store's numeric Apple ID, or empty" }

buildkonfig {
    packageName = "com.quare.blitzsplit.core.profile.generated"
    objectName = "StoreConfig"
    defaultConfigs {
        buildConfigField(
            type = FieldSpec.Type.BOOLEAN,
            name = "GOOGLE_PLAY",
            value = (
                project.property("googlePlay") ==
                    "true"
            ).toString(),
        )
        buildConfigField(
            type = FieldSpec.Type.STRING,
            name = "APP_STORE_ID",
            value = appStoreId,
        )
    }
}
