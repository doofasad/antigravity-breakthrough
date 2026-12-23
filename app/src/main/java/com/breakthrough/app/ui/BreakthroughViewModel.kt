package com.breakthrough.app.ui

import android.app.Application
import android.provider.ContactsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.breakthrough.app.BreakthroughApp
import com.breakthrough.app.data.BreakthroughLogEntity
import com.breakthrough.app.data.BreakthroughSettings
import com.breakthrough.app.data.DigestItemEntity
import com.breakthrough.app.data.UrgentKeywordEntity
import com.breakthrough.app.data.VipContactEntity
import com.breakthrough.app.domain.BreakthroughRuleEngine
import com.breakthrough.app.domain.FocusMode
import com.breakthrough.app.service.PermissionHelper
import com.breakthrough.app.service.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeviceContact(
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String
)

class BreakthroughViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BreakthroughApp
    private val dao = app.database.dao()
    private val settingsRepo = app.settingsRepository
    private val modeManager = app.focusModeManager

    val settings: StateFlow<BreakthroughSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BreakthroughSettings())

    val vipContacts: StateFlow<List<VipContactEntity>> = dao.observeVipContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val urgentKeywords: StateFlow<List<UrgentKeywordEntity>> = dao.observeUrgentKeywords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val logs: StateFlow<List<BreakthroughLogEntity>> = dao.observeLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val digestItems: StateFlow<List<DigestItemEntity>> = dao.observeDigestItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val undeliveredDigestCount: StateFlow<Int> = dao.observeUndeliveredDigestCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _permissionStatus = MutableStateFlow(PermissionHelper.checkAll(app))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _deviceContacts = MutableStateFlow<List<DeviceContact>>(emptyList())
    val deviceContacts: StateFlow<List<DeviceContact>> = _deviceContacts.asStateFlow()

    fun refreshPermissions() {
        _permissionStatus.value = PermissionHelper.checkAll(app)
    }

    fun activateMode(mode: FocusMode, durationMinutes: Int? = mode.defaultDurationMinutes) {
        viewModelScope.launch(Dispatchers.IO) {
            modeManager.activateMode(mode, durationMinutes)
        }
    }

    fun setVipRuleEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setVipRuleEnabled(enabled) }
    }

    fun setRepeatCallEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setRepeatCallEnabled(enabled) }
    }

    fun setRepeatCallParams(count: Int, windowMinutes: Int) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setRepeatCallParams(count, windowMinutes) }
    }

    fun setKeywordRuleEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setKeywordRuleEnabled(enabled) }
    }

    fun setDigestEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setDigestEnabled(enabled) }
    }

    fun completeOnboarding() {
        viewModelScope.launch(Dispatchers.IO) { settingsRepo.setOnboardingCompleted(true) }
    }

    fun addVipContact(name: String, phoneNumber: String) {
        val normalized = BreakthroughRuleEngine.normalizePhoneNumber(phoneNumber)
        if (name.isBlank() || normalized.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertVipContact(
                VipContactEntity(
                    name = name.trim(),
                    phoneNumber = phoneNumber.trim(),
                    normalizedNumber = normalized
                )
            )
        }
    }

    fun removeVipContact(contact: VipContactEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteVipContact(contact) }
    }

    fun addKeyword(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertKeyword(UrgentKeywordEntity(keyword = clean, enabled = true))
        }
    }

    fun removeKeyword(keyword: UrgentKeywordEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteKeyword(keyword) }
    }

    fun deliverDigestNow() {
        viewModelScope.launch(Dispatchers.IO) { modeManager.deliverDigestIfAny() }
    }

    fun clearDigest() {
        viewModelScope.launch(Dispatchers.IO) { dao.clearDigestItems() }
    }

    fun loadDeviceContacts() {
        if (!PermissionHelper.checkAll(app).contactsGranted) return
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val result = mutableListOf<DeviceContact>()
                val seen = mutableSetOf<String>()
                app.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameIdx).orEmpty().trim()
                        val number = cursor.getString(numIdx).orEmpty().trim()
                        val norm = BreakthroughRuleEngine.normalizePhoneNumber(number)
                        if (name.isNotEmpty() && norm.isNotEmpty() && seen.add("$name:$norm")) {
                            result.add(DeviceContact(name, number, norm))
                        }
                    }
                }
                result
            }
            _deviceContacts.value = loaded
        }
    }
}
