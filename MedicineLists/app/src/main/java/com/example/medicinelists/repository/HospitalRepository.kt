
package com.example.medicinelists.repository

import com.example.medicinelists.database.DepartmentDao
import com.example.medicinelists.database.DoctorDao
import com.example.medicinelists.database.HospitalDao
import com.example.medicinelists.database.HospitalEntity
import com.example.medicinelists.network.ApiService
import kotlinx.coroutines.flow.Flow

class HospitalRepository(
    private val dao: HospitalDao,
    private val departmentDao: DepartmentDao,
    private val doctorDao: DoctorDao,
    private val api: ApiService
) {
    val allHospitals: Flow<List<HospitalEntity>> = dao.getAll()

    suspend fun getById(id: Long): HospitalEntity? {
        return dao.getById(id)
    }

    suspend fun insert(hospital: HospitalEntity): Long {
        val localId = dao.insert(hospital)

        try {
            val remoteHospital = api.createHospital(
                hospital.copy(id = 0, remoteId = null)
            )

            dao.update(
                hospital.copy(
                    id = localId,
                    remoteId = remoteHospital.id
                )
            )
        } catch (e: Exception) {
            // Запись останется локально и будет отправлена при синхронизации.
        }

        return localId
    }

    suspend fun update(hospital: HospitalEntity) {
        dao.update(hospital)

        val remoteId = hospital.remoteId ?: return

        try {
            api.updateHospital(
                remoteId,
                hospital.copy(id = remoteId)
            )
        } catch (e: Exception) {
            // Локальные изменения сохраняются.
        }
    }

    suspend fun delete(hospital: HospitalEntity) {
        hospital.remoteId?.let {
            api.deleteHospital(it)
        }

        doctorDao.deleteByHospital(hospital.id)
        departmentDao.deleteByHospital(hospital.id)
        dao.delete(hospital)
    }

    suspend fun synchronizeUpload() {
        val hospitals = dao.getAllOnce()

        hospitals.forEach { hospital ->
            if (hospital.remoteId == null) {
                val remote = api.createHospital(
                    hospital.copy(id = 0, remoteId = null)
                )

                dao.update(
                    hospital.copy(remoteId = remote.id)
                )
            }
        }
    }

    suspend fun synchronizeDownload() {
        val remoteHospitals = api.getHospitals()

        remoteHospitals.forEach { remote ->
            val local = dao.getByClientKey(remote.clientKey)

            if (local != null) {
                dao.update(
                    remote.copy(
                        id = local.id,
                        remoteId = remote.id
                    )
                )
            } else {
                dao.insert(
                    remote.copy(
                        id = 0,
                        remoteId = remote.id
                    )
                )
            }
        }
    }
}
