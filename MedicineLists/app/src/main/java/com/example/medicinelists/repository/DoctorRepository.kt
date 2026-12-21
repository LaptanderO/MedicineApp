
package com.example.medicinelists.repository

import com.example.medicinelists.database.DepartmentDao
import com.example.medicinelists.database.DoctorDao
import com.example.medicinelists.database.DoctorEntity
import com.example.medicinelists.network.ApiService
import kotlinx.coroutines.flow.Flow

class DoctorRepository(
    private val dao: DoctorDao,
    private val api: ApiService,
    private val departmentDao: DepartmentDao
) {
    fun getByDepartment(departmentId: Long): Flow<List<DoctorEntity>> {
        return dao.getByDepartment(departmentId)
    }

    suspend fun getById(id: Long): DoctorEntity? {
        return dao.getById(id)
    }

    suspend fun insert(doctor: DoctorEntity): Long {
        val localId = dao.insert(doctor)

        try {
            val department = departmentDao.getById(doctor.departmentId)
            val remoteDepartmentId = department?.remoteId

            if (remoteDepartmentId != null) {
                val remote = api.createDoctor(
                    doctor.copy(
                        id = 0,
                        remoteId = null,
                        departmentId = remoteDepartmentId
                    )
                )

                dao.update(
                    doctor.copy(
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

    suspend fun update(doctor: DoctorEntity) {
        dao.update(doctor)

        val remoteId = doctor.remoteId ?: return

        try {
            val department = departmentDao.getById(doctor.departmentId)
            val remoteDepartmentId = department?.remoteId ?: return

            api.updateDoctor(
                remoteId,
                doctor.copy(
                    id = remoteId,
                    departmentId = remoteDepartmentId
                )
            )
        } catch (e: Exception) {
            // Локальные изменения сохраняются.
        }
    }

    suspend fun delete(doctor: DoctorEntity) {
        doctor.remoteId?.let {
            api.deleteDoctor(it)
        }

        dao.delete(doctor)
    }

    suspend fun synchronizeUpload() {
        val doctors = dao.getAllOnce()

        doctors.forEach { doctor ->
            if (doctor.remoteId == null) {
                val department = departmentDao.getById(doctor.departmentId)
                val remoteDepartmentId = department?.remoteId ?: return@forEach

                val remote = api.createDoctor(
                    doctor.copy(
                        id = 0,
                        remoteId = null,
                        departmentId = remoteDepartmentId
                    )
                )

                dao.update(
                    doctor.copy(remoteId = remote.id)
                )
            }
        }
    }

    suspend fun synchronizeDownload() {
        val remoteDoctors = api.getDoctors()

        remoteDoctors.forEach { remote ->
            val localDepartment = departmentDao.getAllOnce()
                .firstOrNull { it.remoteId == remote.departmentId }
                ?: return@forEach

            val local = dao.getByClientKey(remote.clientKey)

            if (local != null) {
                dao.update(
                    remote.copy(
                        id = local.id,
                        remoteId = remote.id,
                        departmentId = localDepartment.id
                    )
                )
            } else {
                dao.insert(
                    remote.copy(
                        id = 0,
                        remoteId = remote.id,
                        departmentId = localDepartment.id
                    )
                )
            }
        }
    }
}
