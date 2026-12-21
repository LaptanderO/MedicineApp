
package com.example.medicinelists.network

import com.example.medicinelists.database.HospitalEntity
import com.example.medicinelists.database.DepartmentEntity
import com.example.medicinelists.database.DoctorEntity
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {

    // =========================
    // HOSPITALS
    // =========================

    @GET("hospitals")
    suspend fun getHospitals(): List<HospitalEntity>

    @POST("hospitals")
    suspend fun createHospital(
        @Body hospital: HospitalEntity
    ): HospitalEntity

    @PUT("hospitals/{id}")
    suspend fun updateHospital(
        @Path("id") id: Long,
        @Body hospital: HospitalEntity
    ): HospitalEntity

    @DELETE("hospitals/{id}")
    suspend fun deleteHospital(
        @Path("id") id: Long
    ): Response<Unit>


    // =========================
    // DEPARTMENTS
    // =========================

    @GET("departments")
    suspend fun getDepartments(
        @Query("hospital_id") hospitalId: Long? = null
    ): List<DepartmentEntity>

    @POST("departments")
    suspend fun createDepartment(
        @Body department: DepartmentEntity
    ): DepartmentEntity

    @PUT("departments/{id}")
    suspend fun updateDepartment(
        @Path("id") id: Long,
        @Body department: DepartmentEntity
    ): DepartmentEntity

    @DELETE("departments/{id}")
    suspend fun deleteDepartment(
        @Path("id") id: Long
    ): Response<Unit>


    // =========================
    // DOCTORS
    // =========================

    @GET("doctors")
    suspend fun getDoctors(
        @Query("department_id") departmentId: Long? = null
    ): List<DoctorEntity>

    @POST("doctors")
    suspend fun createDoctor(
        @Body doctor: DoctorEntity
    ): DoctorEntity

    @PUT("doctors/{id}")
    suspend fun updateDoctor(
        @Path("id") id: Long,
        @Body doctor: DoctorEntity
    ): DoctorEntity

    @DELETE("doctors/{id}")
    suspend fun deleteDoctor(
        @Path("id") id: Long
    ): Response<Unit>
}
