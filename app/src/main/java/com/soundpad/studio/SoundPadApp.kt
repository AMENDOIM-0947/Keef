package com.soundpad.studio

import android.app.Application
import com.soundpad.studio.music.DownloadHub
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.music.YtClient

class SoundPadApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MusicLibrary.init(this)   // biblioteca local (favoritos, playlists, histórico, downloads)
        DownloadHub.init(this)
        YtClient.init()           // inicialização leve do NewPipeExtractor (sem rede)
    }
}
