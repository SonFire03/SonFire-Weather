package fr.sonfire.weather

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

class MainActivity: ComponentActivity() {
    private val model by viewModels<WeatherModel>()
    override fun onCreate(savedInstanceState: Bundle?){super.onCreate(savedInstanceState);handleWidget(intent);setContent {WeatherApp(model)}}
    private fun handleWidget(intent: android.content.Intent){val key=intent.getStringExtra("city_key") ?: return;model.state.value.cities.firstOrNull {it.key==key}?.let {model.select(it)}}
    override fun onNewIntent(intent: android.content.Intent){super.onNewIntent(intent);handleWidget(intent)}
    override fun onResume(){super.onResume();model.resume()}
}
