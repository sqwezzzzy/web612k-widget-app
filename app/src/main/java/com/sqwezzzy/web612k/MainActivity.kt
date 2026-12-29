package com.sqwezzzy.web612k

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etUrls = findViewById<EditText>(R.id.et_urls)
        val etJson = findViewById<EditText>(R.id.et_json)
        val btnSavePush = findViewById<Button>(R.id.btn_save_push)
        val btnPin = findViewById<Button>(R.id.btn_pin_widget)

        etUrls.setText(ScheduleRepository.getUrlsText(this))
        etJson.setText(ScheduleRepository.getCachedJson(this))

        btnSavePush.setOnClickListener {
            val rawJson = etJson.text.toString()
            if (ScheduleRepository.parseLessons(rawJson).isEmpty()) {
                Toast.makeText(this, "Невалидный JSON или пустой lessons", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            ScheduleRepository.saveUrlsText(this, etUrls.text.toString())
            ScheduleRepository.saveJson(this, rawJson)
            ScheduleWidgetProvider.refreshAll(this)
            Toast.makeText(this, "Сохранено, виджет обновлён", Toast.LENGTH_SHORT).show()
        }

        btnPin.setOnClickListener {
            val mgr = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, ScheduleWidgetProvider::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(this, "Добавь виджет через меню виджетов лаунчера", Toast.LENGTH_LONG).show()
            }
        }
    }
}
