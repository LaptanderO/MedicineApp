
package com.example.medicinelists

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.medicinelists.database.AppDatabase
import com.example.medicinelists.databinding.ActivityMainBinding
import com.example.medicinelists.fragments.FirstFragment
import com.example.medicinelists.fragments.SecondFragment
import com.example.medicinelists.fragments.ThirdFragment
import com.example.medicinelists.network.RetrofitClient
import com.example.medicinelists.repository.DepartmentRepository
import com.example.medicinelists.repository.DoctorRepository
import com.example.medicinelists.repository.HospitalRepository
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    var selectedHospitalId: Long = -1L
    var selectedDepartmentId: Long = -1L

    private val fragments = listOf(
        FirstFragment(),
        SecondFragment(),
        ThirdFragment()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        selectedHospitalId =
            savedInstanceState?.getLong("hospitalId", -1L) ?: -1L

        selectedDepartmentId =
            savedInstanceState?.getLong("departmentId", -1L) ?: -1L

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        binding.tabLayout.addTab(
            binding.tabLayout.newTab().setText("Учреждения")
        )

        binding.tabLayout.addTab(
            binding.tabLayout.newTab().setText("Отделения")
        )

        binding.tabLayout.addTab(
            binding.tabLayout.newTab().setText("Врачи")
        )

        binding.tabLayout.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    showFragment(tab.position)
                }

                override fun onTabUnselected(tab: TabLayout.Tab) {
                }

                override fun onTabReselected(tab: TabLayout.Tab) {
                }
            }
        )

        if (savedInstanceState == null) {
            showFragment(0)
        } else {
            val selectedTab = savedInstanceState.getInt("selectedTab", 0)
            binding.tabLayout.getTabAt(selectedTab)?.select()
        }

        synchronizeData()
    }

    private fun synchronizeData() {
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val database =
                        AppDatabase.getDatabase(applicationContext)

                    val api = RetrofitClient.apiService

                    val hospitalRepository = HospitalRepository(
                        database.hospitalDao(),
                        database.departmentDao(),
                        database.doctorDao(),
                        api
                    )

                    val departmentRepository = DepartmentRepository(
                        database.departmentDao(),
                        database.doctorDao(),
                        api,
                        database.hospitalDao()
                    )

                    val doctorRepository = DoctorRepository(
                        database.doctorDao(),
                        api,
                        database.departmentDao()
                    )

                    // 1. Получаем больницы с сервера.
                    hospitalRepository.synchronizeDownload()

                    // 2. Отправляем локальные больницы на сервер.
                    hospitalRepository.synchronizeUpload()

                    // 3. Получаем отделения с сервера.
                    departmentRepository.synchronizeDownload()

                    // 4. Отправляем локальные отделения на сервер.
                    departmentRepository.synchronizeUpload()

                    // 5. Получаем врачей с сервера.
                    doctorRepository.synchronizeDownload()

                    // 6. Отправляем локальных врачей на сервер.
                    doctorRepository.synchronizeUpload()
                }

                Toast.makeText(
                    this@MainActivity,
                    "Синхронизация завершена",
                    Toast.LENGTH_SHORT
                ).show()

            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    "Ошибка синхронизации: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showFragment(position: Int) {
        val fragment = fragments[position]

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    fun openDepartments(hospitalId: Long) {
        selectedHospitalId = hospitalId
        selectedDepartmentId = -1L

        binding.tabLayout.getTabAt(1)?.select()
    }

    fun openDoctors(departmentId: Long) {
        selectedDepartmentId = departmentId

        binding.tabLayout.getTabAt(2)?.select()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("hospitalId", selectedHospitalId)
        outState.putLong("departmentId", selectedDepartmentId)
        outState.putInt(
            "selectedTab",
            binding.tabLayout.selectedTabPosition
        )

        super.onSaveInstanceState(outState)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_add) {
            val fragment = supportFragmentManager.findFragmentById(
                R.id.fragmentContainer
            )

            when (fragment) {
                is FirstFragment -> fragment.addHospital()
                is SecondFragment -> fragment.addDepartment()
                is ThirdFragment -> fragment.addDoctor()
            }

            return true
        }

        return super.onOptionsItemSelected(item)
    }
}
