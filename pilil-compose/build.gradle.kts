// AGP 9.x 起 Kotlin 支持为内置（不再 apply org.jetbrains.kotlin.android）
// 这里声明 compose 编译器插件，同时把内置 Kotlin 的 KGP 版本对齐到 2.4.21
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}