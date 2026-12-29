package com.starparty.app

import android.app.Application
import com.starparty.app.data.remote.FirebaseAuthRepository
import com.starparty.app.data.remote.FirestoreStarPartyRepository
import com.starparty.app.data.remote.LiveKitVoiceChatRepository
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
        authRepository = FirebaseAuthRepository()
        voiceRepository = LiveKitVoiceChatRepository(this)
        repository = FirestoreStarPartyRepository(
            activeSpeakerIdsFlow = voiceRepository.activeSpeakerIds,
        )
    }
}
