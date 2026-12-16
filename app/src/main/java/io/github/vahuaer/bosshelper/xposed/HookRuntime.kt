package io.github.vahuaer.bosshelper.xposed

/**
 * Hook 运行模式：
 * - LSPosed 版由 HookMain 注入，模式为 lsposed
 * - Zygisk 独立版由 StandaloneEntry 加载 DEX 后调用，模式为 zygisk
 */
object HookRuntime {
    const val MODE_LSPOSED = "lsposed"
    const val MODE_ZYGISK = "zygisk"

    @Volatile
    var mode: String = MODE_LSPOSED
}
