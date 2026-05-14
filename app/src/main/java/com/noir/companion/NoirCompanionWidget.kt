package com.noir.companion

import android.content.Context
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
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

class NoirCompanionWidget : GlanceAppWidget() {

    companion object {
        val KEY_UI_STATE = androidx.datastore.preferences.core.stringPreferencesKey("ui_state")
        const val STATE_IDLE = "idle"
        const val STATE_GAME_SELECTION = "game_selection"
        const val STATE_DICE_PICK = "dice_pick"
        const val STATE_GAMBLE_RESULT = "gamble_result"
        
        val KEY_DICE_RESULTS = androidx.datastore.preferences.core.stringPreferencesKey("dice_results")
        val KEY_GAMBLE_MSG = androidx.datastore.preferences.core.stringPreferencesKey("gamble_result_msg")
    }

    @Composable
    private fun AdaptiveButton(
        text: String,
        onClick: Action,
        modifier: GlanceModifier = GlanceModifier,
        isSmall: Boolean = false
    ) {
        val label = if (isSmall) {
            when (text.uppercase()) {
                "FEED" -> "F"
                "PLAY" -> "P"
                "KICK" -> "K"
                "DICE" -> "D"
                "BACK" -> "B"
                "UNDER" -> "U"
                "OVER" -> "O"
                "REBORN" -> "R"
                "RESET" -> "S"
                "AGE +1W" -> "A"
                "DONE" -> "D"
                "WAKE UP" -> "W"
                "SLEEP" -> "Z"
                else -> text.take(1)
            }
        } else {
            text
        }

        Button(
            text = label,
            onClick = onClick,
            modifier = if (isSmall) modifier.size(44.dp) else modifier,
            colors = ButtonDefaults.buttonColors(
                backgroundColor = ColorProvider(day = Color.White, night = Color.White),
                contentColor = ColorProvider(day = Color.Black, night = Color.Black)
            )
        )
    }

    @Composable
    private fun DiceContainer(
        diceCount: Int,
        isSmall: Boolean,
        isResult: Boolean = false,
        results: List<Int> = emptyList(),
        packageName: String? = null
    ) {
        val diceSize = 64.dp
        val spacerSize = 8.dp

        if (diceCount == 5) {
            // Quincunx (5-dot) pattern - Using PURE Image components to avoid slice/crop issues
            Column(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Row 1: Top Left and Top Right
                Row(horizontalAlignment = Alignment.CenterHorizontally) {
                    RenderDie(0, isResult, results, diceSize)
                    Spacer(GlanceModifier.width(spacerSize))
                    RenderDie(1, isResult, results, diceSize)
                }
                Spacer(GlanceModifier.height(spacerSize))
                // Row 2: Center
                Row(horizontalAlignment = Alignment.CenterHorizontally) {
                    RenderDie(2, isResult, results, diceSize)
                }
                Spacer(GlanceModifier.height(spacerSize))
                // Row 3: Bottom Left and Bottom Right
                Row(horizontalAlignment = Alignment.CenterHorizontally) {
                    RenderDie(3, isResult, results, diceSize)
                    Spacer(GlanceModifier.width(spacerSize))
                    RenderDie(4, isResult, results, diceSize)
                }
            }
        } else if (!isSmall) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().height(100.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isResult) {
                    results.forEachIndexed { index, value ->
                        if (index > 0) Spacer(GlanceModifier.width(spacerSize))
                        Image(
                            provider = ImageProvider(getDiceDrawable(value)),
                            contentDescription = "Dice $value",
                            modifier = GlanceModifier.size(diceSize)
                        )
                    }
                } else {
                    repeat(diceCount) { index ->
                        if (index > 0) Spacer(GlanceModifier.width(spacerSize))
                        AndroidRemoteViews(
                            remoteViews = RemoteViews(packageName, getDiceLayout(index)),
                            modifier = GlanceModifier.size(diceSize)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val items = if (isResult) results else List(diceCount) { it }
                val chunked = items.chunked(2)
                chunked.forEachIndexed { rowIndex, chunk ->
                    if (rowIndex > 0) Spacer(GlanceModifier.height(spacerSize))
                    Row(horizontalAlignment = Alignment.CenterHorizontally) {
                        chunk.forEachIndexed { colIndex, item ->
                            if (colIndex > 0) Spacer(GlanceModifier.width(spacerSize))
                            if (isResult) {
                                val value = item as Int
                                Image(
                                    provider = ImageProvider(getDiceDrawable(value)),
                                    contentDescription = "Dice $value",
                                    modifier = GlanceModifier.size(diceSize)
                                )
                            } else {
                                val idx = item as Int
                                AndroidRemoteViews(
                                    remoteViews = RemoteViews(packageName, getDiceLayout(idx)),
                                    modifier = GlanceModifier.size(diceSize)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun RenderDie(
        index: Int,
        isResult: Boolean,
        results: List<Int>,
        size: Dp
    ) {
        if (isResult) {
            val value = if (index < results.size) results[index] else 1
            Image(
                provider = ImageProvider(getDiceDrawable(value)),
                contentDescription = "Dice $value",
                modifier = GlanceModifier.size(size)
            )
        } else {
            // Use a representative frame for the roll in the quincunx pattern
            // to avoid AndroidRemoteViews slicing issues entirely
            Image(
                provider = ImageProvider(R.drawable.dice_1_bit),
                contentDescription = "Rolling",
                modifier = GlanceModifier.size(size)
            )
        }
    }

    private fun getDiceDrawable(value: Int): Int = when (value) {
        1 -> R.drawable.dice_1_bit
        2 -> R.drawable.dice_2_bit
        3 -> R.drawable.dice_3_bit
        4 -> R.drawable.dice_4_bit
        5 -> R.drawable.dice_5_bit
        else -> R.drawable.dice_6_bit
    }

    private fun getDiceLayout(index: Int): Int = when (index % 3) {
        0 -> R.layout.widget_dice_anim_1
        1 -> R.layout.widget_dice_anim_2
        else -> R.layout.widget_dice_anim_3
    }

    private fun calculateAge(creationTime: Long): String {
        val diff = System.currentTimeMillis() - creationTime
        
        val minMs = 60_000L
        val hourMs = 3_600_000L
        val dayMs = 86_400_000L
        val weekMs = 604_800_000L
        val monthMs = 2_592_000_000L
        val yearMs = 31_536_000_000L

        val years = diff / yearMs
        val months = (diff % yearMs) / monthMs
        val weeks = (diff % monthMs) / weekMs
        val days = (diff % weekMs) / dayMs
        val hours = (diff % dayMs) / hourMs
        val minutes = (diff % hourMs) / minMs

        val parts = mutableListOf<String>()
        if (years > 0) parts.add("${years}y")
        if (months > 0) parts.add("${months}mo")
        if (weeks > 0) parts.add("${weeks}w")
        if (days > 0) parts.add("${days}d")
        if (hours > 0) parts.add("${hours}h")
        if (minutes > 0 && years == 0L && months == 0L) parts.add("${minutes}m")

        return if (parts.isEmpty()) "0m" else parts.joinToString(" ")
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = PetDatabase.getDatabase(context).petDao()
        val initialPet = try {
            dao.getPet() ?: PetEntity()
        } catch (e: Exception) {
            PetEntity()
        }

        provideContent {
            val size = LocalSize.current
            // User reports W=110dp for standard widgets.
            // Setting threshold to 80dp to ensure full text labels appear on their device.
            val isSmall = size.width < 80.dp
            
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            
            val currentHunger = prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] ?: initialPet.hunger
            val currentMood = prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] ?: initialPet.mood
            val currentIsDead = prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] ?: initialPet.isDead
            val currentCreation = prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] ?: initialPet.creationTimestamp
            val isSleeping = prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] ?: initialPet.isSleeping
            val uiState = prefs[KEY_UI_STATE] ?: STATE_IDLE

            val now = System.currentTimeMillis()
            val ageMs = now - currentCreation
            val dayMs = 86_400_000L
            val diceCount = when {
                ageMs >= 365 * dayMs -> 5
                ageMs >= 30 * dayMs -> 4
                ageMs >= 7 * dayMs -> 3
                else -> 2
            }

            val ageString = calculateAge(currentCreation)

            Column(
                modifier = GlanceModifier.fillMaxSize().background(Color.Black),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Age: $ageString",
                    style = TextStyle(
                        color = ColorProvider(day = Color.White, night = Color.White),
                        fontWeight = FontWeight.Bold
                    )
                )
                
                // Debug Size Display - REMOVE AFTER TESTING
                Text(
                    text = "W: ${size.width.value}dp | H: ${size.height.value}dp",
                    style = TextStyle(color = ColorProvider(day = Color.Gray, night = Color.Gray), fontSize = 10.sp)
                )
                
                Spacer(GlanceModifier.height(4.dp))

                Text(
                    text = "H: ${currentHunger}% | M: ${currentMood}%",
                    style = TextStyle(color = ColorProvider(day = Color.White, night = Color.White))
                )

                Spacer(GlanceModifier.height(12.dp))

                if (currentIsDead) {
                    Image(
                        provider = ImageProvider(R.drawable.tombstone),
                        contentDescription = "Tombstone",
                        modifier = GlanceModifier.size(100.dp)
                    )
                } else if (isSleeping) {
                    AndroidRemoteViews(
                        remoteViews = RemoteViews(context.packageName, R.layout.widget_sleep_anim),
                        modifier = GlanceModifier.height(100.dp).fillMaxWidth()
                    )
                } else if (uiState == STATE_DICE_PICK) {
                    DiceContainer(
                        diceCount = diceCount,
                        isSmall = size.width < 260.dp,
                        packageName = context.packageName
                    )
                } else if (uiState == STATE_GAMBLE_RESULT) {
                    val resultsString = prefs[KEY_DICE_RESULTS] ?: ""
                    val results = resultsString.split(",").filter { it.isNotEmpty() }.map { it.toInt() }
                    DiceContainer(
                        diceCount = diceCount,
                        isSmall = size.width < 260.dp,
                        isResult = true,
                        results = results,
                        packageName = context.packageName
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

                Spacer(GlanceModifier.height(12.dp))

                Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (currentIsDead) {
                        AdaptiveButton(
                            text = "REBORN",
                            onClick = actionRunCallback<ResetActionCallback>(),
                            isSmall = isSmall
                        )
                    } else {
                        when (uiState) {
                            STATE_IDLE -> {
                                Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AdaptiveButton(
                                            text = "FEED",
                                            onClick = actionRunCallback<FeedActionCallback>(),
                                            isSmall = isSmall
                                        )
                                        Spacer(GlanceModifier.width(if (isSmall) 4.dp else 8.dp))
                                        AdaptiveButton(
                                            text = "PLAY",
                                            onClick = actionRunCallback<ChangeUiStateCallback>(
                                                actionParametersOf(ChangeUiStateCallback.PARAM_NEW_STATE to STATE_GAME_SELECTION)
                                            ),
                                            isSmall = isSmall
                                        )
                                    }
                                    
                                    Spacer(GlanceModifier.height(if (isSmall) 4.dp else 8.dp))
                                    
                                    Row(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AdaptiveButton(
                                            text = "KICK",
                                            onClick = actionRunCallback<KickActionCallback>(),
                                            isSmall = isSmall
                                        )
                                        Spacer(GlanceModifier.width(if (isSmall) 4.dp else 8.dp))
                                        AdaptiveButton(
                                            text = "AGE +1W",
                                            onClick = actionRunCallback<AgePetActionCallback>(),
                                            isSmall = isSmall
                                        )
                                    }

                                    Spacer(GlanceModifier.height(if (isSmall) 4.dp else 8.dp))

                                    AdaptiveButton(
                                        text = "RESET",
                                        onClick = actionRunCallback<ResetActionCallback>(),
                                        isSmall = isSmall
                                    )
                                }
                            }
                            STATE_GAME_SELECTION -> {
                                Row(horizontalAlignment = Alignment.CenterHorizontally) {
                                    AdaptiveButton(
                                        text = "DICE",
                                        onClick = actionRunCallback<ChangeUiStateCallback>(
                                            actionParametersOf(ChangeUiStateCallback.PARAM_NEW_STATE to STATE_DICE_PICK)
                                        ),
                                        isSmall = isSmall
                                    )
                                    Spacer(GlanceModifier.width(if (isSmall) 4.dp else 8.dp))
                                    AdaptiveButton(
                                        text = "BACK",
                                        onClick = actionRunCallback<ChangeUiStateCallback>(
                                            actionParametersOf(ChangeUiStateCallback.PARAM_NEW_STATE to STATE_IDLE)
                                        ),
                                        isSmall = isSmall
                                    )
                                }
                            }
                            STATE_DICE_PICK -> {
                                val threshold = diceCount * 3
                                Text(
                                    text = if (isSmall) "<= $threshold?" else "Under/Equal $threshold or Over $threshold?",
                                    style = TextStyle(color = ColorProvider(day = Color.White, night = Color.White))
                                )
                                Spacer(GlanceModifier.height(8.dp))
                                Row(horizontalAlignment = Alignment.CenterHorizontally) {
                                    AdaptiveButton(
                                        text = "UNDER",
                                        onClick = actionRunCallback<GambleActionCallback>(
                                            actionParametersOf(GambleActionCallback.PARAM_CHOICE to GambleActionCallback.CHOICE_UNDER)
                                        ),
                                        isSmall = isSmall
                                    )
                                    Spacer(GlanceModifier.width(if (isSmall) 4.dp else 8.dp))
                                    AdaptiveButton(
                                        text = "OVER",
                                        onClick = actionRunCallback<GambleActionCallback>(
                                            actionParametersOf(GambleActionCallback.PARAM_CHOICE to GambleActionCallback.CHOICE_OVER)
                                        ),
                                        isSmall = isSmall
                                    )
                                }
                            }
                            STATE_GAMBLE_RESULT -> {
                                val resultMsg = prefs[KEY_GAMBLE_MSG] ?: ""
                                Text(
                                    text = resultMsg,
                                    style = TextStyle(color = ColorProvider(day = Color.White, night = Color.White))
                                )
                                Spacer(GlanceModifier.height(8.dp))
                                AdaptiveButton(
                                    text = "DONE",
                                    onClick = actionRunCallback<ChangeUiStateCallback>(
                                        actionParametersOf(ChangeUiStateCallback.PARAM_NEW_STATE to STATE_IDLE)
                                    ),
                                    isSmall = isSmall
                                )
                            }
                        }
                    }
                    
                    if (uiState == STATE_IDLE && !currentIsDead) {
                        val dailySleep = prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] ?: 0L
                        val calendar = java.util.Calendar.getInstance()
                        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
                        
                        val eightHoursMs = 8 * 60 * 60 * 1000L
                        val canSleepMore = dailySleep < eightHoursMs
                        
                        val isSad = currentHunger > 70 || currentMood < 35
                        val canGoToSleep = !isSad
                        
                        if ((hour >= 22 || hour < 6 || isSleeping) && (canSleepMore || isSleeping)) {
                            if (canGoToSleep || isSleeping) {
                                Spacer(GlanceModifier.height(if (isSmall) 4.dp else 8.dp))
                                AdaptiveButton(
                                    text = if (isSleeping) "WAKE UP" else "SLEEP",
                                    onClick = actionRunCallback<SleepActionCallback>(),
                                    isSmall = isSmall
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
class ChangeUiStateCallback : ActionCallback {
    companion object {
        val PARAM_NEW_STATE = ActionParameters.Key<String>("new_state")
    }
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val newState = parameters[PARAM_NEW_STATE] ?: NoirCompanionWidget.STATE_IDLE
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[NoirCompanionWidget.KEY_UI_STATE] = newState
        }
        NoirCompanionWidget().update(context, glanceId)
    }
}

@Keep
class AgePetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            val oneWeekMs = 7L * 24 * 60 * 60 * 1000
            val newTimestamp = pet.creationTimestamp - oneWeekMs
            val updated = pet.copy(creationTimestamp = newTimestamp)
            dao.insertOrUpdate(updated)
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = newTimestamp
            }
            NoirCompanionWidget().update(context, glanceId)
        } catch (e: Exception) {
            Log.e("NOIR", "AGE Error: ${e.message}")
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
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val newPet = PetEntity()
            dao.insertOrUpdate(newPet)
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = newPet.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = newPet.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = newPet.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = newPet.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = newPet.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = newPet.dailySleepDurationMs
                prefs[NoirCompanionWidget.KEY_UI_STATE] = NoirCompanionWidget.STATE_IDLE
            }
            NoirCompanionWidget().update(context, glanceId)
        } catch (e: Exception) {
            Log.e("NOIR", "RESET Error: ${e.message}")
        }
    }
}

@Keep
class GambleActionCallback : ActionCallback {
    companion object {
        val PARAM_CHOICE = ActionParameters.Key<String>("choice")
        const val CHOICE_UNDER = "under"
        const val CHOICE_OVER = "over"
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val choice = parameters[PARAM_CHOICE] ?: return
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            val now = System.currentTimeMillis()
            val ageMs = now - pet.creationTimestamp
            val dayMs = 86_400_000L
            val diceCount = when {
                ageMs >= 365 * dayMs -> 5
                ageMs >= 30 * dayMs -> 4
                ageMs >= 7 * dayMs -> 3
                else -> 2
            }
            val results = (1..diceCount).map { (1..6).random() }
            val sum = results.sum()
            val threshold = diceCount * 3
            val win = if (choice == CHOICE_UNDER) sum <= threshold else sum > threshold
            val moodChange = if (win) 15 else 0
            val newMood = (pet.mood + moodChange).coerceIn(0, 100)
            val updated = pet.copy(
                mood = newMood,
                lastInteractionTimestamp = System.currentTimeMillis(),
                lastInteractionType = "GAMBLE"
            )
            dao.insertOrUpdate(updated)
            val resultMsg = if (win) "Rolled $sum: Win! (+15)" else "Rolled $sum: Lose"
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
                prefs[NoirCompanionWidget.KEY_UI_STATE] = NoirCompanionWidget.STATE_GAMBLE_RESULT
                prefs[NoirCompanionWidget.KEY_GAMBLE_MSG] = resultMsg
                prefs[NoirCompanionWidget.KEY_DICE_RESULTS] = results.joinToString(",")
            }
            NoirCompanionWidget().update(context, glanceId)
        } catch (e: Exception) {
            Log.e("NOIR", "GAMBLE Error: ${e.message}")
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
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
            val newHunger = (pet.hunger - 10).coerceAtLeast(0)
            val updated = pet.copy(
                hunger = newHunger,
                isDead = pet.isDead || (newHunger >= 100 && pet.mood <= 0),
                lastInteractionTimestamp = System.currentTimeMillis(),
                lastInteractionType = "FEED"
            )
            dao.insertOrUpdate(updated)
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
        } catch (e: Exception) {
            Log.e("NOIR", "FEED Error: ${e.message}")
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
        try {
            val dao = PetDatabase.getDatabase(context).petDao()
            val pet = dao.getPet() ?: PetEntity()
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
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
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
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[androidx.datastore.preferences.core.intPreferencesKey("hunger")] = updated.hunger
                prefs[androidx.datastore.preferences.core.intPreferencesKey("mood")] = updated.mood
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isDead")] = updated.isDead
                prefs[androidx.datastore.preferences.core.longPreferencesKey("creation")] = updated.creationTimestamp
                prefs[androidx.datastore.preferences.core.booleanPreferencesKey("isSleeping")] = updated.isSleeping
                prefs[androidx.datastore.preferences.core.longPreferencesKey("dailySleep")] = updated.dailySleepDurationMs
            }
            NoirCompanionWidget().update(context, glanceId)
        } catch (e: Exception) {
            Log.e("NOIR", "SLEEP Error: ${e.message}")
        }
    }
}