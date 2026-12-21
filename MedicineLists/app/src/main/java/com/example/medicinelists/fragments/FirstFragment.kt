
package com.example.medicinelists.fragments

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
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
import com.example.medicinelists.database.HospitalEntity
import com.example.medicinelists.databinding.FragmentFirstBinding
import com.example.medicinelists.network.RetrofitClient
import com.example.medicinelists.repository.HospitalRepository
import kotlinx.coroutines.launch

class FirstFragment : Fragment() {

    private var _binding: FragmentFirstBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: HospitalRepository
    private lateinit var adapter: ItemAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFirstBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val database = AppDatabase.getDatabase(requireContext())

        repository = HospitalRepository(
            database.hospitalDao(),
            database.departmentDao(),
            database.doctorDao(),
            RetrofitClient.apiService
        )

        adapter = ItemAdapter(
            onItemClick = {
                (requireActivity() as MainActivity).openDepartments(it.id)
            },
            onEditClick = {
                editHospital(it.id)
            },
            onDeleteClick = {
                deleteHospital(it.id)
            }
        )

        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.allHospitals.collect { hospitals ->
                    adapter.submitList(
                        hospitals.map {
                            ListItem(
                                id = it.id,
                                name = it.name,
                                description = "Адрес: ${it.address}\nТелефон: ${it.phone}"
                            )
                        }
                    )
                }
            }
        }
    }

    fun addHospital() {
        showHospitalDialog()
    }

    private fun editHospital(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            val hospital = repository.getById(id) ?: return@launch
            showHospitalDialog(hospital)
        }
    }

    private fun showHospitalDialog(hospital: HospitalEntity? = null) {
        val context = requireContext()

        val nameInput = EditText(context).apply {
            hint = "Название учреждения"
            setText(hospital?.name ?: "")
        }

        val addressInput = EditText(context).apply {
            hint = "Адрес"
            setText(hospital?.address ?: "")
        }

        val phoneInput = EditText(context).apply {
            hint = "Номер телефона"
            setText(hospital?.phone ?: "")
            inputType = android.text.InputType.TYPE_CLASS_PHONE
        }

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 8)
            addView(nameInput)
            addView(addressInput)
            addView(phoneInput)
        }

        AlertDialog.Builder(context)
            .setTitle(
                if (hospital == null) {
                    "Добавить учреждение"
                } else {
                    "Изменить учреждение"
                }
            )
            .setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = nameInput.text.toString().trim()
                val address = addressInput.text.toString().trim()
                val phone = phoneInput.text.toString().trim()

                if (name.isBlank() || address.isBlank() || phone.isBlank()) {
                    Toast.makeText(
                        context,
                        "Заполните все поля",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        if (hospital == null) {
                            repository.insert(
                                HospitalEntity(
                                    name = name,
                                    address = address,
                                    phone = phone
                                )
                            )
                        } else {
                            repository.update(
                                hospital.copy(
                                    name = name,
                                    address = address,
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

    private fun deleteHospital(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            val hospital = repository.getById(id) ?: return@launch

            AlertDialog.Builder(requireContext())
                .setTitle("Удаление учреждения")
                .setMessage(
                    "Удалить медицинское учреждение «${hospital.name}» " +
                            "и связанные с ним отделения и врачей?"
                )
                .setPositiveButton("Удалить") { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            repository.delete(hospital)

                            Toast.makeText(
                                requireContext(),
                                "Учреждение и связанные данные удалены",
                                Toast.LENGTH_SHORT
                            ).show()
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
