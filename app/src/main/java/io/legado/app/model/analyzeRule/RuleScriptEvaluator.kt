package io.legado.app.model.analyzeRule

import com.script.SimpleBindings

/** Injects a module-owned JS runtime into Legado rule evaluation. */
fun interface RuleScriptEvaluator {
    fun eval(script: String, bindings: SimpleBindings): Any?

    /** Optional module-owned state bridge. Default no-ops preserve non-Reader callers. */
    fun putSessionValue(key: String, value: String?) = Unit

    fun getSessionValue(key: String): String? = null
}
