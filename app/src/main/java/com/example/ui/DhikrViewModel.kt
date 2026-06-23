package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CustomDhikr
import com.example.data.DhikrData
import com.example.data.DhikrItem
import com.example.data.DhikrRepository
import com.example.data.UserStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class DhikrViewModel(private val repository: DhikrRepository) : ViewModel() {

    val userStats: StateFlow<UserStats> = repository.userStatsFlow
        .combine(MutableStateFlow(Unit)) { stats, _ ->
            stats ?: UserStats()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserStats()
        )

    val customDhikrs: StateFlow<List<CustomDhikr>> = repository.customDhikrsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Manual toggle override. If null, we rely on current hour.
    private val _manualEveningOverride = MutableStateFlow<Boolean?>(null)
    val manualEveningOverride = _manualEveningOverride.asStateFlow()

    // Determine if it is Evening based on hour (before 6am or after 6pm)
    val isEveningMode: StateFlow<Boolean> = combine(userStats, _manualEveningOverride) { _, manual ->
        manual ?: run {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            hour < 6 || hour >= 18
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Dialogue states
    private val _showRewardDialog = MutableStateFlow<DhikrItem?>(null)
    val showRewardDialog = _showRewardDialog.asStateFlow()

    private val _showUniverseCompleted = MutableStateFlow(false)
    val showUniverseCompleted = _showUniverseCompleted.asStateFlow()

    // Active custom misbaha selection
    private val _activeTasbihText = MutableStateFlow("سبحان الله")
    val activeTasbihText = _activeTasbihText.asStateFlow()

    private val _activeTasbihTarget = MutableStateFlow(33) // 0 for infinity
    val activeTasbihTarget = _activeTasbihTarget.asStateFlow()

    private val _activeTasbihSessionCount = MutableStateFlow(0)
    val activeTasbihSessionCount = _activeTasbihSessionCount.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultCustomDhikrs()
        }
    }

    fun toggleEveningMode() {
        _manualEveningOverride.value = !isEveningMode.value
    }

    // Floating text cue events queue
    private val _floatingWordQueue = MutableStateFlow<List<String>>(emptyList())
    val floatingWordQueue = _floatingWordQueue.asStateFlow()

    fun triggerFloatingWord(word: String) {
        _floatingWordQueue.value = _floatingWordQueue.value + word
    }

    fun popFloatingWord() {
        _floatingWordQueue.value = _floatingWordQueue.value.drop(1)
    }

    // Master increment for the active Azkhar list
    fun performDhikrTap() {
        val countNow = isEveningMode.value
        val list = if (isEveningMode.value) DhikrData.EVENING_DHIKRS else DhikrData.MORNING_DHIKRS
        val stats = userStats.value
        val index = if (isEveningMode.value) stats.eveningDhikrIndex else stats.morningDhikrIndex
        val activeItem = list[index % list.size]
        val completedCount = if (isEveningMode.value) stats.eveningDhikrCompletedCount else stats.morningDhikrCompletedCount

        triggerFloatingWord(activeItem.fw.random())

        viewModelScope.launch {
            if (isEveningMode.value) {
                repository.incrementEveningProgress()
            } else {
                repository.incrementMorningProgress()
            }

            val nextValue = completedCount + 1
            if (nextValue >= activeItem.c) {
                // Completed this dhikr level!
                _showRewardDialog.value = activeItem // Trigger celebration details modal

                // Check list completion
                val nextIndex = index + 1
                if (nextIndex >= list.size) {
                    _showUniverseCompleted.value = true // Fully completed the 30 steps!
                }
            }
        }
    }

    fun dismissRewardDialog() {
        _showRewardDialog.value = null
    }

    fun dismissSuccessDialog() {
        _showUniverseCompleted.value = false
    }

    fun restartJourney() {
        viewModelScope.launch {
            if (isEveningMode.value) {
                repository.resetEveningIndex()
            } else {
                repository.resetMorningIndex()
            }
            _showUniverseCompleted.value = false
        }
    }

    fun selectTasbihDhikr(text: String, target: Int) {
        _activeTasbihText.value = text
        _activeTasbihTarget.value = target
        _activeTasbihSessionCount.value = 0
    }

    fun tapCustomTasbih() {
        val nextCount = _activeTasbihSessionCount.value + 1
        val target = _activeTasbihTarget.value
        val stats = userStats.value

        viewModelScope.launch {
            val isRoundDone = target > 0 && nextCount >= target
            repository.incrementTasbih(isRoundDone)

            if (isRoundDone) {
                _activeTasbihSessionCount.value = 0
            } else {
                _activeTasbihSessionCount.value = nextCount
            }
        }
    }

    fun resetTasbihSession() {
        viewModelScope.launch {
            _activeTasbihSessionCount.value = 0
            repository.resetTasbihSession()
        }
    }

    fun setTasbihTarget(target: Int) {
        _activeTasbihTarget.value = target
        _activeTasbihSessionCount.value = 0
    }

    fun addCustomTasbihDhikr(text: String, target: Int) {
        viewModelScope.launch {
            repository.addCustomDhikr(text, target)
        }
    }

    fun deleteCustomTasbihDhikr(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomDhikr(id)
        }
    }

    // Force game level skip
    fun skipToNextLevel() {
        viewModelScope.launch {
            val stats = userStats.value
            val list = if (isEveningMode.value) DhikrData.EVENING_DHIKRS else DhikrData.MORNING_DHIKRS
            val index = if (isEveningMode.value) stats.eveningDhikrIndex else stats.morningDhikrIndex
            val nextIndex = (index + 1)
            if (nextIndex >= list.size) {
                _showUniverseCompleted.value = true
            } else {
                if (isEveningMode.value) {
                    repository.setEveningIndex(nextIndex)
                } else {
                    repository.setMorningIndex(nextIndex)
                }
            }
        }
    }
}

class DhikrViewModelFactory(private val repository: DhikrRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DhikrViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DhikrViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
