package com.willone.willdesign.core.data.pin

import com.willone.willdesign.core.database.PinDao
import com.willone.willdesign.core.database.PinEntity
import com.willone.willdesign.core.domain.PinRepository
import com.willone.willdesign.core.model.Pin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultPinRepository @Inject constructor(private val dao: PinDao) : PinRepository {
    override fun observePins(designId: String): Flow<List<Pin>> = dao.observe(designId).map { list ->
        list.map { Pin(it.id, it.designId, it.title, it.x, it.y, it.z, it.createdAt) }
    }

    override suspend fun addPin(designId: String, title: String, x: Float, y: Float, z: Float): Long =
        dao.insert(PinEntity(designId = designId, title = title.trim(), x = x, y = y, z = z, createdAt = System.currentTimeMillis()))

    override suspend fun deletePin(id: Long) = dao.delete(id)
}
