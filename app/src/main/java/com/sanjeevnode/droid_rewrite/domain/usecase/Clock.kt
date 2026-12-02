package com.sanjeevnode.droid_rewrite.domain.usecase

/** Time source, injectable for tests. */
fun interface Clock {
    fun nowMillis(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}
