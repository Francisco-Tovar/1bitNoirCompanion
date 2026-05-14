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
            val newHunger = (pet.hunger + 5).coerceAtMost(100)
            val newMood = (pet.mood - 5).coerceAtLeast(0)
            val shouldDie = newHunger >= 100 && newMood <= 0
            
            val updated = pet.copy(
                hunger = newHunger,
                mood = newMood,
                isDead = pet.isDead || shouldDie
            )
            dao.insertOrUpdate(updated)
            
            // Trigger Widget Update using State
            androidx.glance.appwidget.GlanceAppWidgetManager(context).getGlanceIds(NoirCompanionWidget::class.java).forEach { glanceId ->
                androidx.glance.appwidget.state.updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                    prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                    prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                    prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                }
                NoirCompanionWidget().update(context, glanceId)
            }
        } else {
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
