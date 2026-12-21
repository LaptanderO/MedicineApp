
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
import com.example.medicinelists.database.DepartmentEntity
import com.example.medicinelists.databinding.FragmentSecondBinding
import com.example.medicinelists.network.RetrofitClient
import com.example.medicinelists.repository.DepartmentRepository
import kotlinx.coroutines.launch

class SecondFragment : Fragment() {

    private var _binding: FragmentSecondBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: DepartmentRepository
    private lateinit var adapter: ItemAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecondBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val database = AppDatabase.getDatabase(requireContext())

        repository = DepartmentRepository(
            database.departmentDao(),
            database.doctorDao(),
            RetrofitClient.apiService,
            database.hospitalDao()
        )

        adapter = ItemAdapter(
            onItemClick = {
                (requireActivity() as MainActivity).openDoctors(it.id)
            },
            onEditClick = {
                editDepartment(it.id)
            },
            onDeleteClick = {
                deleteDepartment(it.id)
            }
        )

        binding.recyclerView.layoutManager =
            LinearLayoutManager(requireContext())

        binding.recyclerView.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val hospitalId =
                    (requireActivity() as MainActivity).selectedHospitalId

                if (hospitalId == -1L) {
                    adapter.submitList(emptyList())
                } else {
                    repository.getByHospital(hospitalId).collect { departments ->
                        adapter.submitList(
                            departments.map {
                                ListItem(
                                    id = it.id,
                                    name = it.name,
                                    description = "Медицинское отделение"
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    fun addDepartment() {
        val hospitalId =
            (requireActivity() as MainActivity).selectedHospitalId

        if (hospitalId == -1L) {
            Toast.makeText(
                requireContext(),
                "Сначала выберите медицинское учреждение",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        showDepartmentDialog()
    }

    private fun editDepartment(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            val department = repository.getById(id) ?: return@launch
            showDepartmentDialog(department)
        }
    }

    private fun showDepartmentDialog(
        department: DepartmentEntity? = null
    ) {
        val context = requireContext()

        val nameInput = EditText(context).apply {
            hint = "Название отделения"
            setText(department?.name ?: "")
        }

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 8, 48, 8)
            addView(nameInput)
        }

        AlertDialog.Builder(context)
            .setTitle(
                if (department == null) {
                    "Добавить отделение"
                } else {
                    "Изменить отделение"
                }
            )
            .setView(layout)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = nameInput.text.toString().trim()

                if (name.isBlank()) {
                    Toast.makeText(
                        context,
                        "Введите название отделения",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }

                val hospitalId =
                    (requireActivity() as MainActivity).selectedHospitalId

                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        if (department == null) {
                            repository.insert(
                                DepartmentEntity(
                                    hospitalId = hospitalId,
                                    name = name
                                )
                            )
                        } else {
                            repository.update(
                                department.copy(name = name)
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

    private fun deleteDepartment(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
            val department = repository.getById(id) ?: return@launch

            AlertDialog.Builder(requireContext())
                .setTitle("Удаление отделения")
                .setMessage(
                    "Удалить отделение «${department.name}» и всех связанных врачей?"
                )
                .setPositiveButton("Удалить") { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        try {
                            repository.delete(department)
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
