package com.sarama.autora

import android.app.Application
import com.sarama.autora.data.SettingsDataStore
import com.sarama.autora.data.WifiMotorDatabase
import com.sarama.autora.data.WifiMotorRepository
import com.sarama.autora.network.LocalIpScanner
import com.sarama.autora.network.MotorHttpClient
import com.sarama.autora.network.MotorWebSocketClient

class WifiMotorApp : Application() {
    lateinit var repository: WifiMotorRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = WifiMotorDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        val sharedOkHttp = MotorHttpClient.createDefaultSharedClient()
        val httpClient = MotorHttpClient(sharedOkHttp)
        val webSocketClient = MotorWebSocketClient(sharedOkHttp)
        val ipScanner = LocalIpScanner(this)
        repository = WifiMotorRepository(
            context = this,
            dao = database.wifiMotorDao(),
            settingsStore = settingsStore,
            httpClient = httpClient,
            ipScanner = ipScanner,
            webSocketClient = webSocketClient
        )
    }
}
