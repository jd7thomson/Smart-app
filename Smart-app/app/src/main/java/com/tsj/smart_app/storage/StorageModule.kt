package com.tsj.smart_app.storage

import android.content.Context
import android.os.Environment
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    @Provides
    @Singleton
    fun provideWikiStore(@ApplicationContext ctx: Context): WikiStore {
        // App-private external storage: /storage/emulated/0/Android/data/com.tsj.smart_app/files/Documents/Smart-app
        //
        // Why not the public DIRECTORY_DOCUMENTS path: Android 10+ scoped
        // storage blocks app writes to shared public dirs without
        // MANAGE_EXTERNAL_STORAGE (a Play-Store-restricted permission).
        //
        // App-private external storage is writable with zero permissions, is
        // browsable via Android's Files app at Android/data/com.tsj.smart_app/files/,
        // survives app updates, and is deleted on uninstall (acceptable for
        // v1; a Slice-2 follow-up will add SAF so the user can pick a vault
        // root that survives uninstall and is directly editable in Obsidian).
        val documents = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: ctx.filesDir
        val root = java.io.File(documents, "Smart-app").absolutePath
        return WikiStoreImpl(rootPath = root)
    }
}
