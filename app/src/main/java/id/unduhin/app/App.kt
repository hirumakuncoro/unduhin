package id.unduhin.app

import android.app.Application
import java.io.File

class App : Application() {
    val engine by lazy { Engine(this) }
    val updater by lazy { Updater(engine, File(cacheDir, "upd")) }
    val downloads by lazy { Downloads(this, engine, History(File(filesDir, "history.json"))) }
}
