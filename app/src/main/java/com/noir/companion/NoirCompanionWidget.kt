package com.noir.companion

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import android.widget.RemoteViews
import android.widget.Toast
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.noir.companion.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class NoirCompanionWidget : GlanceAppWidget() {

    private fun calculateAge(creationTime: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - creationTime
        
        val minutes = (diff / (1000 * 60)) % 60
        val hours = (diff / (1000 * 60 * 60)) % 24
        val days = (diff / (1000 * 60 * 60 * 24)) % 7
        val weeks = (diff / (1000 * 60 * 60 * 24 * 7)) % 4
        val months = (diff / (1000 * 60 * 60 * 24 * 30)) % 12
        val years = (diff / (1000L * 60 * 60 * 24 * 365))

        return when {
            years > 0 -> "${years}y ${months}mo ${weeks}w ${days}d"
            months > 0 -> "${months}mo ${weeks}w ${days}d"
            weeks > 0 -> "${weeks}w ${days}d"
            days > 0 -> "${days}d ${hours}h"
            else -> "${minutes}m"
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Log.e("NOIR", "provideGlance called")
        // Initial load (Fallback if preferences are empty)
        val dao = PetDatabase.getDatabase(context).petDao()
        val initialPet = dao.getPet() ?: PetEntity()

        provideContent {
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            
            val currentHunger = prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] ?: initialPet.hunger
            val currentMood = prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] ?: initialPet.mood
            val currentIsDead = prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] ?: initialPet.isDead
            val currentCreation = prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] ?: initialPet.creationTimestamp

            val ageString = calculateAge(currentCreation)

            Column(
                modifier = GlanceModifier.fillMaxSize().background(Color.Black),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Age Display
                Text(
                    text = "Age: $ageString",
                    style = TextStyle(
                        color = ColorProvider(day = Color.White, night = Color.White),
                        fontWeight = FontWeight.Bold
                    )
                )
                
                Spacer(GlanceModifier.height(4.dp))

                // Status bar (Reactive now)
                Text(
                    text = "H: ${currentHunger}% | M: ${currentMood}%",
                    style = TextStyle(color = ColorProvider(day = Color.White, night = Color.White))
                )

                Spacer(GlanceModifier.height(16.dp))

                // The Animation or Tombstone
                if (currentIsDead) {
                    Image(
                        provider = ImageProvider(R.drawable.tombstone),
                        contentDescription = "Tombstone",
                        modifier = GlanceModifier.size(100.dp)
                    )
                } else if (prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] == true) {
                    AndroidRemoteViews(
                        remoteViews = RemoteViews(context.packageName, R.layout.widget_sleep_anim),
                        modifier = GlanceModifier.height(100.dp).fillMaxWidth()
                    )
                } else {
                    val isHappy = currentMood > 80 && currentHunger < 20
                    val isSad = currentHunger > 70 || currentMood < 35
                    
                    val animLayout = when {
                        isHappy -> R.layout.widget_happy_anim
                        isSad -> R.layout.widget_sad_anim
                        else -> R.layout.widget_idle_anim
                    }
                    
                    AndroidRemoteViews(
                        remoteViews = RemoteViews(context.packageName, animLayout),
                        modifier = GlanceModifier.height(100.dp).fillMaxWidth()
                    )
                }

                Spacer(GlanceModifier.height(16.dp))

                // Actions
                if (currentIsDead) {
                    Button(
                        text = "REBORN",
                        onClick = actionRunCallback<ResetActionCallback>(),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                            contentColor = ColorProvider(day = Color.Black, night = Color.Black)
                        )
                    )
                } else {
                    Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Button(
                                text = "FEED",
                                onClick = actionRunCallback<FeedActionCallback>(),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                                    contentColor = ColorProvider(day = Color.Black, night = Color.Black)
                                )
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Button(
                                text = "PLAY",
                                onClick = actionRunCallback<PlayActionCallback>(),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                                    contentColor = ColorProvider(day = Color.Black, night = Color.Black)
                                )
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Button(
                                text = "KICK",
                                onClick = actionRunCallback<KickActionCallback>(),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                                    contentColor = ColorProvider(day = Color.Black, night = Color.Black)
                                )
                            )
                        }
                        
                        // Sleep Logic
                        val isSleeping = prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] == true
                        val dailySleep = prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] ?: 0L
                        val calendar = java.util.Calendar.getInstance()
                        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
                        
                        val eightHoursMs = 8 * 60 * 60 * 1000L
                        val canSleepMore = dailySleep < eightHoursMs
                        
                        // Only allow sleeping if not Sad (unless it's already asleep, then allow waking up)
                        val isSad = currentHunger > 70 || currentMood < 35
                        val canGoToSleep = !isSad
                        
                        if ((hour >= 22 || hour < 6 || isSleeping) && (canSleepMore || isSleeping)) {
                            if (canGoToSleep || isSleeping) {
                                Spacer(GlanceModifier.height(8.dp))
                                Button(
                                    text = if (isSleeping) "WAKE UP" else "SLEEP",
                                    onClick = actionRunCallback<SleepActionCallback>(),
                                    colors = ButtonDefaults.buttonColors(
                                        backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                                        contentColor = ColorProvider(day = Color.Black, night = Color.Black)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Keep
class ResetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.e("NOIR", "RESET Triggered")
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val newPet = PetEntity()
            dao.insertOrUpdate(newPet) // Full reset
            
            withContext(Dispatchers.Main) {
                MediaPlayer.create(context, R.raw.click)?.let { mp ->
                    mp.setOnCompletionListener { player -> player.release() }
                    mp.start()
                }
                Toast.makeText(context, "Life begins anew...", Toast.LENGTH_SHORT).show()
            }
            
            Log.e("NOIR", "Calling updateAppWidgetState")
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = newPet.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = newPet.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = newPet.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = newPet.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = newPet.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = newPet.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
            Log.e("NOIR", "update finished")
        } catch (e: Exception) {
            Log.e("NOIR", "RESET Error: ${e.message}")
        }
    }
}

@Keep
class FeedActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.e("NOIR", "FEED Triggered")
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            Log.e("NOIR", "FEED Before - H: ${pet.hunger}, M: ${pet.mood}")
            
            val newHunger = (pet.hunger - 10).coerceAtLeast(0)
            val updated = pet.copy(
                hunger = newHunger,
                isDead = pet.isDead || (newHunger >= 100 && pet.mood <= 0),
                lastInteractionTimestamp = System.currentTimeMillis(),
                lastInteractionType = "FEED"
            )
            dao.insertOrUpdate(updated)
            Log.e("NOIR", "FEED After - H: ${updated.hunger}, M: ${updated.mood}")

            withContext(Dispatchers.Main) {
                MediaPlayer.create(context, R.raw.click)?.let { mp ->
                    mp.setOnCompletionListener { player -> player.release() }
                    mp.start()
                }
                Toast.makeText(context, "Pet Fed!", Toast.LENGTH_SHORT).show()
            }
            
            Log.e("NOIR", "Calling updateAppWidgetState")
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
            Log.e("NOIR", "update finished")
        } catch (e: Exception) {
            Log.e("NOIR", "FEED Error: ${e.message}")
        }
    }
}

@Keep
class PlayActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.e("NOIR", "PLAY Triggered")
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            Log.e("NOIR", "PLAY Before - H: ${pet.hunger}, M: ${pet.mood}")

            val newMood = (pet.mood + 10).coerceAtMost(100)
            val updated = pet.copy(
                mood = newMood,
                isDead = pet.isDead || (pet.hunger >= 100 && newMood <= 0),
                lastInteractionTimestamp = System.currentTimeMillis(),
                lastInteractionType = "PLAY"
            )
            dao.insertOrUpdate(updated)
            Log.e("NOIR", "PLAY After - H: ${updated.hunger}, M: ${updated.mood}")

            withContext(Dispatchers.Main) {
                MediaPlayer.create(context, R.raw.click)?.let { mp ->
                    mp.setOnCompletionListener { player -> player.release() }
                    mp.start()
                }
                Toast.makeText(context, "Playing!", Toast.LENGTH_SHORT).show()
            }
            
            Log.e("NOIR", "Calling updateAppWidgetState")
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
            Log.e("NOIR", "update finished")
        } catch (e: Exception) {
            Log.e("NOIR", "PLAY Error: ${e.message}")
        }
    }
}

@Keep
class KickActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.e("NOIR", "KICK Triggered")
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            Log.e("NOIR", "KICK Before - H: ${pet.hunger}, M: ${pet.mood}")

            val newHunger = (pet.hunger + 10).coerceAtMost(100)
            val newMood = (pet.mood - 10).coerceAtLeast(0)
            val updated = pet.copy(
                hunger = newHunger,
                mood = newMood,
                isDead = pet.isDead || (newHunger >= 100 && newMood <= 0),
                lastInteractionTimestamp = System.currentTimeMillis(),
                lastInteractionType = "KICK"
            )
            dao.insertOrUpdate(updated)
            Log.e("NOIR", "KICK After - H: ${updated.hunger}, M: ${updated.mood}")

            withContext(Dispatchers.Main) {
                MediaPlayer.create(context, R.raw.click)?.let { mp ->
                    mp.setOnCompletionListener { player -> player.release() }
                    mp.start()
                }
                Toast.makeText(context, "Ouch!", Toast.LENGTH_SHORT).show()
            }
            
            Log.e("NOIR", "Calling updateAppWidgetState")
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
            Log.e("NOIR", "update finished")
        } catch (e: Exception) {
            Log.e("NOIR", "KICK Error: ${e.message}")
        }
    }
}

@Keep
class SleepActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        Log.e("NOIR", "SLEEP/WAKE Triggered")
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            
            val now = System.currentTimeMillis()
            val isNewDay = (now - pet.lastSleepResetTimestamp) > (24 * 60 * 60 * 1000L)
            val currentDailySleep = if (isNewDay) 0L else pet.dailySleepDurationMs
            
            val updated = pet.copy(
                isSleeping = !pet.isSleeping,
                dailySleepDurationMs = currentDailySleep,
                lastSleepResetTimestamp = if (isNewDay) now else pet.lastSleepResetTimestamp,
                lastInteractionTimestamp = now,
                lastInteractionType = "SLEEP_TOGGLE"
            )
            dao.insertOrUpdate(updated)

            withContext(Dispatchers.Main) {
                MediaPlayer.create(context, R.raw.click)?.let { mp ->
                    mp.setOnCompletionListener { player -> player.release() }
                    mp.start()
                }
                Toast.makeText(context, if (updated.isSleeping) "Goodnight..." else "Good morning!", Toast.LENGTH_SHORT).show()
            }
            
            Log.e("NOIR", "Calling updateAppWidgetState")
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
            Log.e("NOIR", "update finished")
        } catch (e: Exception) {
            Log.e("NOIR", "SLEEP Error: ${e.message}")
        }
    }
}
