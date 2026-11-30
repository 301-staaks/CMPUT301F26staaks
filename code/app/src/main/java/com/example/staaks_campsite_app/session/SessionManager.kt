package com.example.staaks_campsite_app.session

import com.example.staaks_campsite_app.data.model.UserType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object SessionManager {
    private var _state = MutableStateFlow<SessionState?>(null)
    var state: StateFlow<SessionState?> = _state
    fun onLogin(
        uid: String,
        type: UserType,
        profileImageId: String
    ) {
        _state.value = SessionState(uid, type, "admin", profileImageId)
    }

    fun updateProfileImage(imageId: String) {
        _state.value = _state.value?.copy(profileImageId = imageId)
    }
}