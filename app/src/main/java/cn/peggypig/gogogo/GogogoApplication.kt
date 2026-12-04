package cn.peggypig.gogogo

import android.app.Application
import android.content.Context
import cn.peggypig.gogogo.core.EngineRuntime
import cn.peggypig.gogogo.data.CertRepository
import cn.peggypig.gogogo.data.ConfigRepository
import cn.peggypig.gogogo.service.NotificationFactory

class GogogoApplication : Application() {
    lateinit var configRepository: ConfigRepository
        private set
    lateinit var certRepository: CertRepository
        private set
    lateinit var engineRuntime: EngineRuntime
        private set

    override fun onCreate() {
        super.onCreate()
        configRepository = ConfigRepository(this)
        certRepository = CertRepository(this)
        engineRuntime = EngineRuntime(this, configRepository, certRepository)
        NotificationFactory.createChannels(this)
    }
}

val Context.gogogoApp: GogogoApplication
    get() = applicationContext as GogogoApplication
