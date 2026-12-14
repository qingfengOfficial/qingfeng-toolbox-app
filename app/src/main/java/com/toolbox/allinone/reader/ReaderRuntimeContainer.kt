package com.toolbox.allinone.reader

import android.content.Context

/**
 * Application-scoped composition root for Reader book-source state.
 * The bounded pool survives ReaderHub → ReaderScreen navigation so a source keeps its
 * own rule session across search, book details, TOC and chapter loading.
 * Music runtime objects are deliberately not referenced here.
 */
class ReaderRuntimeContainer(context: Context) {
    private val appContext = context.applicationContext

    val bookSourceRepository: ReaderBookSourceRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ReaderBookSourceRepository(appContext)
    }

    val bookSourceEnginePool: ReaderBookSourceEnginePool by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ReaderBookSourceEnginePool(bookSourceRepository)
    }
}
