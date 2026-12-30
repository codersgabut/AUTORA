package id.sarama.autora

import android.app.Application
import id.sarama.autora.data.SettingsDataStore
import id.sarama.autora.data.WifiMotorDatabase
import id.sarama.autora.data.WifiMotorRepository
import id.sarama.autora.network.LocalIpScanner
import id.sarama.autora.network.MotorHttpClient
import id.sarama.autora.network.MotorWebSocketClient

class WifiMotorApp : Application() {
    lateinit var repository: WifiMotorRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = WifiMotorDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        val sharedOkHttp = MotorHttpClient.createDefaultSharedClient()
        val httpClient = MotorHttpClient(sharedOkHttp, context = this)
        val webSocketClient = MotorWebSocketClient(sharedOkHttp, context = this)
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
