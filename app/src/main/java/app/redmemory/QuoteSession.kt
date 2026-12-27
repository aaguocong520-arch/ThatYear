package app.redmemory

/**
 * 本次启动的语录：
 * 每次打开 App 随机取一句，开屏与主界面共用同一句；
 * 双击可随机换一句（尽量不重复当前这句）。
 */
object QuoteSession {

    private var index = -1

    /** 当前语录（首次访问时随机生成） */
    fun current(): Quote {
        if (index < 0) index = randomIndex()
        return read(index)
    }

    /** 随机换一句，返回新语录 */
    fun shuffle(): Quote {
        val n = runCatching { NativeCore.quoteCount() }.getOrDefault(0)
        if (n <= 1) { index = 0; return read(0) }
        var next = index
        repeat(6) {
            val cand = randomIndex()
            if (cand != index) { next = cand; return@repeat }
        }
        if (next == index) next = (index + 1) % n
        index = next
        return read(index)
    }

    private fun randomIndex(): Int {
        val n = runCatching { NativeCore.quoteCount() }.getOrDefault(0)
        if (n <= 0) return 0
        return (Math.random() * n).toInt().coerceIn(0, n - 1)
    }

    private fun read(i: Int): Quote {
        val raw = runCatching { NativeCore.quoteAt(i) }.getOrNull()
        if (raw.isNullOrEmpty()) return NativeCore.todayQuote()
        val parsed: Quote? = runCatching { Quote.parse(raw!!) }.getOrNull()
        return parsed ?: NativeCore.todayQuote()
    }
}
