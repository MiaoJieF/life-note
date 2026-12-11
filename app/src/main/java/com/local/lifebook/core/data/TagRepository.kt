package com.local.lifebook.core.data

import com.local.lifebook.core.database.dao.TagDao
import com.local.lifebook.core.database.entity.TagEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** 全局标签。按名称去重，已存在时不重复插入。 */
@Singleton
class TagRepository @Inject constructor(
    private val tagDao: TagDao,
) {

    val tags: Flow<List<TagEntity>> = tagDao.observeAll()

    suspend fun ensureTag(name: String, color: Int = 0) {
        if (name.isNotBlank()) {
            tagDao.insertIfAbsent(TagEntity(name = name.trim(), color = color))
        }
    }

    suspend fun delete(tag: TagEntity) = tagDao.delete(tag)
}
