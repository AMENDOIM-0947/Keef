package com.soundpad.studio.music

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import java.io.File

/** Faixa -> MediaItem. Usa o arquivo baixado quando existir (toca offline); senão a URI lazy `ytaudio`. */
fun Track.toMediaItem(): MediaItem {
    val local = MusicLibrary.localPathFor(id)
    val uri = if (local != null) Uri.fromFile(File(local)) else YtClient.audioUri(id)
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setArtworkUri(thumb?.let { Uri.parse(it) })
                .setExtras(Bundle().apply { putLong("dur", durationSec) })
                .build()
        )
        .build()
}

fun MediaItem.toTrack(): Track = Track(
    id = mediaId,
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    thumb = mediaMetadata.artworkUri?.toString(),
    durationSec = mediaMetadata.extras?.getLong("dur") ?: 0L
)
