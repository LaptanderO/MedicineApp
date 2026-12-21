
package com.example.medicinelists.repository

import com.example.medicinelists.database.DepartmentDao
import com.example.medicinelists.database.DepartmentEntity
import com.example.medicinelists.database.DoctorDao
import com.example.medicinelists.database.HospitalDao
import com.example.medicinelists.network.ApiService
import kotlinx.coroutines.flow.Flow

class DepartmentRepository(
    private val dao: DepartmentDao,
    private val doctorDao: DoctorDao,
    private val api: ApiService,
    private val hospitalDao: HospitalDao
) {
    fun getByHospital(hospitalId: Long): Flow<List<DepartmentEntity>> {
        return dao.getByHospital(hospitalId)
    }

    suspend fun getById(id: Long): DepartmentEntity? {
        return dao.getById(id)
    }

    suspend fun insert(department: DepartmentEntity): Long {
        val localId = dao.insert(department)

        try {
            val hospital = hospitalDao.getById(department.hospitalId)
            val remoteHospitalId = hospital?.remoteId

            if (remoteHospitalId != null) {
                val remote = api.createDepartment(
                    department.copy(
                        id = 0,
                        remoteId = null,
                        hospitalId = remoteHospitalId
                    )
                )

                dao.update(
                    department.copy(
                        id = localId,
                        remoteId = remote.id
                    )
                )
            }
        } catch (e: Exception) {
            // Запись останется локально для последующей синхронизации.
        }

        return localId
    }

    suspend fun update(department: DepartmentEntity) {
        dao.update(department)

        val remoteId = department.remoteId ?: return

        try {
            val hospital = hospitalDao.getById(department.hospitalId)
            val remoteHospitalId = hospital?.remoteId ?: return

            api.updateDepartment(
                remoteId,
                department.copy(
                    id = remoteId,
                    hospitalId = remoteHospitalId
                )
            )
        } catch (e: Exception) {
            // Локальные изменения сохраняются.
        }
    }

    suspend fun delete(department: DepartmentEntity) {
        department.remoteId?.let {
            api.deleteDepartment(it)
        }

        doctorDao.deleteByDepartment(department.id)
        dao.delete(department)
    }

    suspend fun synchronizeUpload() {
        val departments = dao.getAllOnce()

        departments.forEach { department ->
            if (department.remoteId == null) {
                val hospital = hospitalDao.getById(department.hospitalId)
                val remoteHospitalId = hospital?.remoteId ?: return@forEach

                val remote = api.createDepartment(
                    department.copy(
                        id = 0,
                        remoteId = null,
                        hospitalId = remoteHospitalId
                    )
                )

                dao.update(
                    department.copy(remoteId = remote.id)
                )
            }
        }
    }

    suspend fun synchronizeDownload() {
        val remoteDepartments = api.getDepartments()

        remoteDepartments.forEach { remote ->
            val localHospital = hospitalDao.getAllOnce()
                .firstOrNull { it.remoteId == remote.hospitalId }
                ?: return@forEach

            val local = dao.getByClientKey(remote.clientKey)

            if (local != null) {
                dao.update(
                    remote.copy(
                        id = local.id,
                        remoteId = remote.id,
                        hospitalId = localHospital.id
                    )
                )
            } else {
                dao.insert(
                    remote.copy(
                        id = 0,
                        remoteId = remote.id,
                        hospitalId = localHospital.id
                    )
                )
            }
        }
    }
}
