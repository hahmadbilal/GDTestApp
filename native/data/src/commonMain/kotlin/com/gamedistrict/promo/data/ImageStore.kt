package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.ImageProbe
import com.gamedistrict.promo.domain.WorkQueue

/** Disk image cache, 20 MB, least recently used first (SRS FR-63, FR-64; design §4). Main-thread API. */
class ImageStore(
    private val files: FileStore,
    private val downloader: ImageDownloader,
    private val probe: ImageProbe,
    private val clock: () -> Long,
    private val work: WorkQueue = DirectWork,
) {
    fun ensure(url: String, done: (String?) -> Unit): Unit = TODO("S3")
    fun cachedPath(url: String): String? = TODO("S3")
    fun trim(pinned: Set<String>): Unit = TODO("S3")
}

/** Runs tasks inline; for code that is already on a background thread, and for tests. */
object DirectWork : WorkQueue {
    override fun <T> submit(task: () -> T, onMain: (T) -> Unit) = onMain(task())
}
