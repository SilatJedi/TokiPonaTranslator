rootProject.name = "TokiPonaTranslator"
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
// :core     translation engine (English <-> toki pona), no dependencies
// :sitelen  sitelen sitelen layout/rendering engine and sitelen pona encoding; uses :core
// :composeApp  the app: Compose UI, ViewModel, platform code; uses both
// :testkit  helpers shared by the modules' tests (snapshots, test dictionary)
include(":core", ":sitelen", ":composeApp", ":testkit")
