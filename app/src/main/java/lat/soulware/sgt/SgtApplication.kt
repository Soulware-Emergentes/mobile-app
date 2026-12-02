package lat.soulware.sgt

import android.app.Application
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

class SgtApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MapLibre.getInstance(this)
        // OpenStreetMap's tile servers ask every client to say who it is.
        HttpRequestUtil.setOkHttpClient(container.httpClient)
    }
}
