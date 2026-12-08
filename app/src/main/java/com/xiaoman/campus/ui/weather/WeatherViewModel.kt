package com.xiaoman.campus.ui.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.weather.CityOption
import com.xiaoman.campus.data.weather.WeatherInfo
import com.xiaoman.campus.data.weather.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherViewModel(private val container: AppContainer) : ViewModel() {
    val weather: StateFlow<WeatherState> = container.weatherRepository.state

    private val _settings = MutableStateFlow<AppSettings?>(null)
    val settings: StateFlow<AppSettings?> = _settings.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsStore.flow.collect { _settings.value = it }
        }
    }

    private val _results = MutableStateFlow<List<CityOption>>(emptyList())
    val results: StateFlow<List<CityOption>> = _results.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    fun refreshIfNeeded() {
        viewModelScope.launch { container.weatherRepository.ensureFresh() }
    }

    fun refresh() {
        viewModelScope.launch { container.weatherRepository.refresh(force = true) }
    }

    fun search(query: String) {
        viewModelScope.launch {
            _searching.value = true
            _results.value = container.weatherRepository.searchCities(query)
            _searching.value = false
        }
    }

    fun choose(city: CityOption) {
        viewModelScope.launch {
            container.weatherRepository.setCity(city.name, city.latitude, city.longitude)
        }
    }

    fun current(): WeatherInfo? = weather.value.data
}
