package com.clubtrack.ai

import android.app.Application
import com.clubtrack.ai.data.auth.AuthManager
import com.clubtrack.ai.data.repository.ClubRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ClubTrackApplication : Application() {

    lateinit var repository: ClubRepository
        private set

    lateinit var authManager: AuthManager
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        val firebaseAuth = FirebaseAuth.getInstance()
        val firestore = FirebaseFirestore.getInstance()
        repository = ClubRepository(firebaseAuth, firestore)
        authManager = AuthManager(repository)
    }
}
