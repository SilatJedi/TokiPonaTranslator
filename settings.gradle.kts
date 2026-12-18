rootProject.name = "TokiPonaTranslator"
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
// :core     translation engine (English <-> toki pona), no dependencies
// :sitelen  sitelen sitelen layout/rendering engine and sitelen pona encoding; uses :core
// :composeApp  the shared app: Compose UI, ViewModel, platform code; desktop, iOS and web entry points; uses both
// :androidApp  the Android app (MainActivity, manifest); uses :composeApp
// :testkit  helpers shared by the modules' tests (snapshots, test dictionary)
include(":core", ":sitelen", ":composeApp", ":androidApp", ":testkit")
