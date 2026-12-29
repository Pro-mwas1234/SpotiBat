/*
 * SpotiBat (2026) | Modified work based on YumaPlayer by MuwMix
 * ArchiveTune (2026) | Original work by © Rukamori
 * GPL-3.0 License | Contributors: see git history
 */

package re.muwmix.yuma.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import re.muwmix.yuma.models.NewsItem
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NewsRepository
    @Inject
    constructor() {
        // SpotiBat has no news server yet. Return an empty feed.
        suspend fun fetchNews(): List<NewsItem> = withContext(Dispatchers.IO) { emptyList() }

        suspend fun fetchNewsContent(id: String): String = ""

        fun getCachedItem(id: String): NewsItem? = null
    }
