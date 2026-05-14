package com.noir.companion

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class PetEvolutionWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val database = PetDatabase.getDatabase(context)
        val dao = database.petDao()
        
        val pet = dao.getPet()
        if (pet != null) {
            val now = System.currentTimeMillis()
            
            // Check for daily sleep reset (24h)
            val isNewDay = (now - pet.lastSleepResetTimestamp) > (24 * 60 * 60 * 1000L)
            var currentDailySleep = if (isNewDay) 0L else pet.dailySleepDurationMs
            
            val isCurrentlySleeping = pet.isSleeping
            val eightHoursMs = 8 * 60 * 60 * 1000L
            
            // If sleeping, increment counter and check if we should wake up
            var finalIsSleeping = isCurrentlySleeping
            if (isCurrentlySleeping) {
                currentDailySleep += (20 * 60 * 1000L) // +20 mins (worker interval)
                if (currentDailySleep >= eightHoursMs) {
                    finalIsSleeping = false
                }
            }

            // Stats only drain if NOT sleeping
            val newHunger = if (finalIsSleeping) pet.hunger else (pet.hunger + 5).coerceAtMost(100)
            val newMood = if (finalIsSleeping) pet.mood else (pet.mood - 5).coerceAtLeast(0)
            val shouldDie = newHunger >= 100 && newMood <= 0
            
            val updated = pet.copy(
                hunger = newHunger,
                mood = newMood,
                isDead = pet.isDead || shouldDie,
                isSleeping = finalIsSleeping,
                dailySleepDurationMs = currentDailySleep,
                lastSleepResetTimestamp = if (isNewDay) now else pet.lastSleepResetTimestamp
            )
            dao.insertOrUpdate(updated)
            
            // Trigger Widget Update using State
            androidx.glance.appwidget.GlanceAppWidgetManager(context).getGlanceIds(NoirCompanionWidget::class.java).forEach { glanceId ->
                androidx.glance.appwidget.state.updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                    prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                    prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                    prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                    prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
                }
                NoirCompanionWidget().update(context, glanceId)
            }
        }
 else {
            // Initial initialization if missing
            val newPet = PetEntity()
            dao.insertOrUpdate(newPet)
            androidx.glance.appwidget.GlanceAppWidgetManager(context).getGlanceIds(NoirCompanionWidget::class.java).forEach { glanceId ->
                androidx.glance.appwidget.state.updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = newPet.hunger
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = newPet.mood
                    prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = newPet.isDead
                    prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = newPet.creationTimestamp
                }
                NoirCompanionWidget().update(context, glanceId)
            }
        }

        return Result.success()
    }
}
