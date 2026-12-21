
package com.example.medicinelists.fragments

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.medicinelists.MainActivity
import com.example.medicinelists.adapter.ItemAdapter
import com.example.medicinelists.adapter.ListItem
import com.example.medicinelists.database.AppDatabase
import com.example.medicinelists.database.DoctorEntity
import com.example.medicinelists.databinding.FragmentThirdBinding
import com.example.medicinelists.network.RetrofitClient
import com.example.medicinelists.repository.DoctorRepository
import kotlinx.coroutines.launch
import java.util.Calendar

class ThirdFragment : Fragment() {

    private var _binding: FragmentThirdBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: DoctorRepository
    private lateinit var adapter: ItemAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentThirdBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val database = AppDatabase.getDatabase(requireContext())

        repository = DoctorRepository(
            database.doctorDao(),
            RetrofitClient.apiService,
            database.departmentDao()
        )

        adapter = ItemAdapter(
            onItemClick = {
                callDoctor(
                    it.description.substringAfter("Телефон: ").trim()
                )
            },
            onEditClick = {
                editDoctor(it.id)
            },
            onDeleteClick = {
                deleteDoctor(it.id)
            }
        )

        binding.recyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.recyclerView.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                val departmentId =
                    (requireActivity() as MainActivity).selectedDepartmentId

                if (departmentId == -1L) {
                    adapter.submitList(emptyList())
                } else {
                    repository.getByDepartment(departmentId).collect { doctors ->

                        adapter.submitList(
                            doctors.map { doctor ->

                                val fullName = listOf(
                                    doctor.lastName,
                                    doctor.firstName,
                                    doctor.middleName
                                )
                                    .filter { it.isNotBlank() }
                                    .joinToString(" ")

                                ListItem(
                                    id = doctor.id,
                                    name = fullName.ifBlank { doctor.fullName },
                                    description = """
                                        Дата рождения: ${doctor.birthDate}
                                        Пол: ${doctor.gender}
                                        Специализация: ${doctor.specialization}
                                        Телефон: ${doctor.phone}
                                    """.trimIndent()
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    fun addDoctor() {
        val departmentId =
            (requireActivity() as MainActivity).selectedDepartmentId

        if (departmentId == -1L) {
            Toast.makeText(
                requireContext(),
                "Сначала выберите отделение",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        showDoctorDialog()
    }

    private fun editDoctor(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            val doctor = repository.getById(id) ?: return@launch
            showDoctorDialog(doctor)
        }
    }

    private fun showDoctorDialog(doctor: DoctorEntity? = null) {
        val context = requireContext()

        val lastNameInput = EditText(context).apply {
            hint = "Фамилия"
            setText(doctor?.lastName ?: "")
        }

        val firstNameInput = EditText(context).apply {
            hint = "Имя"
            setText(doctor?.firstName ?: "")
        }

        val middleNameInput = EditText(context).apply {
            hint = "Отчество"
            setText(doctor?.middleName ?: "")
        }

        val birthDateInput = EditText(context).apply {
            hint = "Дата рождения"
            setText(
                if (doctor?.birthDate == "Не указана") {
                    ""
                } else {
                    doctor?.birthDate ?: ""
                }
            )
            isFocusable = false
            isClickable = true
        }

        birthDateInput.setOnClickListener {
            val calendar = Calendar.getInstance()

            DatePickerDialog(
                context,
                { _, year, month, day ->
                    birthDateInput.setText(
                        String.format(
                            "%02d.%02d.%04d",
                            day,
                            month + 1,
                            year
                        )
                    )
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }

        val genderGroup = RadioGroup(context).apply {
            orientation = RadioGroup.HORIZONTAL
        }

        val maleButton = RadioButton(context).apply {
            text = "Мужской"
            id = View.generateViewId()
        }

        val femaleButton = RadioButton(context).apply {
            text = "Женский"
            id = View.generateViewId()
        }

        genderGroup.addView(maleButton)
        genderGroup.addView(femaleButton)

        when (doctor?.gender) {
            "Мужской" -> genderGroup.check(maleButton.id)
            "Женский" -> genderGroup.check(femaleButton.id)
        }

        val specializationInput = EditText(context).apply {
            hint = "Специализация"
            setText(doctor?.specialization ?: "")
        }

        val phoneInput = EditText(context).apply {
            hint = "Номер телефона"
            setText(doctor?.phone ?: "")
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 8)

            addView(lastNameInput)
            addView(firstNameInput)
            addView(middleNameInput)
            addView(birthDateInput)
            addView(genderGroup)
            addView(specializationInput)
            addView(phoneInput)
        }

        AlertDialog.Builder(context)
            .setTitle(
                if (doctor == null) {
                    "Добавить врача"
                } else {
                    "Изменить врача"
                }
            )
            .setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->

                val lastName = lastNameInput.text.toString().trim()
                val firstName = firstNameInput.text.toString().trim()
                val middleName = middleNameInput.text.toString().trim()
                val birthDate = birthDateInput.text.toString().trim()
                val specialization =
                    specializationInput.text.toString().trim()
                val phone = phoneInput.text.toString().trim()

                val gender = when (genderGroup.checkedRadioButtonId) {
                    maleButton.id -> "Мужской"
                    femaleButton.id -> "Женский"
                    else -> ""
                }

                if (
                    lastName.isBlank() ||
                    firstName.isBlank() ||
                    birthDate.isBlank() ||
                    gender.isBlank() ||
                    specialization.isBlank() ||
                    phone.isBlank()
                ) {
                    Toast.makeText(
                        context,
                        "Заполните все обязательные поля",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                val fullName = listOf(
                    lastName,
                    firstName,
                    middleName
                )
                    .filter { it.isNotBlank() }
                    .joinToString(" ")

                val departmentId =
                    (requireActivity() as MainActivity).selectedDepartmentId

                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        if (doctor == null) {
                            repository.insert(
                                DoctorEntity(
                                    departmentId = departmentId,
                                    fullName = fullName,
                                    lastName = lastName,
                                    firstName = firstName,
                                    middleName = middleName,
                                    birthDate = birthDate,
                                    gender = gender,
                                    specialization = specialization,
                                    phone = phone
                                )
                            )
                        } else {
                            repository.update(
                                doctor.copy(
                                    fullName = fullName,
                                    lastName = lastName,
                                    firstName = firstName,
                                    middleName = middleName,
                                    birthDate = birthDate,
                                    gender = gender,
                                    specialization = specialization,
                                    phone = phone
                                )
                            )
                        }
                    } catch (e: Exception) {
                        Toast.makeText(
                            context,
                            "Ошибка сохранения: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun deleteDoctor(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {

            val doctor = repository.getById(id) ?: return@launch

            AlertDialog.Builder(requireContext())
                .setTitle("Удаление врача")
                .setMessage("Удалить врача «${doctor.fullName}»?")
                .setPositiveButton("Удалить") { _, _ ->

                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            repository.delete(doctor)
                        } catch (e: Exception) {
                            Toast.makeText(
                                requireContext(),
                                "Ошибка удаления: ${e.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private fun callDoctor(phone: String) {
        if (phone.isBlank()) return

        val intent = Intent(
            Intent.ACTION_DIAL,
            Uri.parse("tel:${Uri.encode(phone)}")
        )

        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
