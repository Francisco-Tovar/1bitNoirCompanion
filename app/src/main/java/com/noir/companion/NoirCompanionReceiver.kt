package com.noir.companion

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.ExistingPeriodicWorkPolicy
import java.util.concurrent.TimeUnit

class NoirCompanionReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NoirCompanionWidget()
    
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        
        // Schedule the 20-minute aging loop
        val evolutionWorkRequest = PeriodicWorkRequestBuilder<PetEvolutionWorker>(
            20, TimeUnit.MINUTES
        ).build()
        
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "PetEvolutionWork",
            ExistingPeriodicWorkPolicy.UPDATE,
            evolutionWorkRequest
        )
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WorkManager.getInstance(context).cancelUniqueWork("PetEvolutionWork")
    }
}
