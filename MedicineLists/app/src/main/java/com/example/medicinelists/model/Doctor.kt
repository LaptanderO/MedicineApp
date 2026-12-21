
package com.example.medicinelists.model

data class Doctor(
    val id: Long = 0,
    val departmentId: Long,
    val fullName: String,
    val specialization: String,
    val phone: String
)
