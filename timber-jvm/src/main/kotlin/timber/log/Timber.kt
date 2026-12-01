package timber.log

/** Minimal JVM Timber replacement for the shared InnerTube and lyrics sources. */
object Timber {
    private fun log(level: String, tag: String?, message: String, args: Array<out Any?>) {
        if (System.getProperty("auramusic.desktop.verbose") != "true") return
        val rendered = if (args.isEmpty()) message else runCatching {
            String.format(message, *args)
        }.getOrDefault(message)
        val prefix = tag?.let { "[$it/$level]" } ?: "[InnerTube/$level]"
        println("$prefix $rendered")
    }

    fun v(message: String, vararg args: Any?) = log("V", null, message, args)
    fun d(message: String, vararg args: Any?) = log("D", null, message, args)
    fun i(message: String, vararg args: Any?) = log("I", null, message, args)
    fun w(message: String, vararg args: Any?) = log("W", null, message, args)
    fun e(message: String, vararg args: Any?) = log("E", null, message, args)
    fun e(t: Throwable, message: String, vararg args: Any?) {
        log("E", null, message, args)
        if (System.getProperty("auramusic.desktop.verbose") == "true") t.printStackTrace()
    }

    /** Scoped logger used by providers that write `Timber.tag(TAG).d(...)`. */
    fun tag(tag: String): Tagged = Tagged(tag)

    class Tagged internal constructor(private val tag: String) {
        fun v(message: String, vararg args: Any?) = log("V", tag, message, args)
        fun d(message: String, vararg args: Any?) = log("D", tag, message, args)
        fun i(message: String, vararg args: Any?) = log("I", tag, message, args)
        fun w(message: String, vararg args: Any?) = log("W", tag, message, args)
        fun e(message: String, vararg args: Any?) = log("E", tag, message, args)
        fun e(t: Throwable, message: String, vararg args: Any?) {
            log("E", tag, message, args)
            if (System.getProperty("auramusic.desktop.verbose") == "true") t.printStackTrace()
        }
    }
}
