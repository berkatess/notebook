package com.ba.domain.settings.usecase

import com.ba.domain.settings.model.ThemeMode
import com.ba.domain.settings.repository.SettingsRepository
import javax.inject.Inject

class SetThemeModeUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }
}