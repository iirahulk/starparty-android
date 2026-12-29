package com.starparty.app

import android.app.Application
import com.starparty.app.data.local.StarPartyDatabase
import com.starparty.app.data.repository.LocalAuthRepository
import com.starparty.app.data.repository.LocalStarPartyRepository
import com.starparty.app.data.repository.LocalVoiceChatRepository
import com.starparty.app.domain.repository.AuthRepository
import com.starparty.app.domain.repository.StarPartyRepository
import com.starparty.app.domain.repository.VoiceChatRepository

class StarPartyApp : Application() {
    lateinit var repository: StarPartyRepository
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var voiceRepository: VoiceChatRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = StarPartyDatabase.getInstance(this)
        repository = LocalStarPartyRepository(db)
        authRepository = LocalAuthRepository()
        voiceRepository = LocalVoiceChatRepository()
    }
}
