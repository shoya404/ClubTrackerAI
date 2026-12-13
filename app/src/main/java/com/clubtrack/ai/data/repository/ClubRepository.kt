package com.clubtrack.ai.data.repository

import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.models.EventRegistration
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.data.models.User
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

sealed class Resource<out T> {
    data object Loading : Resource<Nothing>()
    data class Success<T>(val data: T) : Resource<T>()
    data class Error<T>(val message: String, val data: T? = null) : Resource<T>()
}

data class UserEventRegistration(
    val event: Event,
    val registration: EventRegistration
)

@OptIn(ExperimentalCoroutinesApi::class)
class ClubRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    companion object {
        const val DEFAULT_CLUB_ID = "c1"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_MEMBERS = "members"
        private const val COLLECTION_EVENTS = "events"
        private const val COLLECTION_TASKS = "tasks"
        private const val COLLECTION_CLUBS = "clubs"
        private const val COLLECTION_REGISTRATIONS = "registrations"
    }

    private val _authUid = MutableStateFlow(firebaseAuth.currentUser?.uid)
    val authUid: StateFlow<String?> = _authUid.asStateFlow()

    @Volatile
    private var isAuthenticating = false

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _authUid.value = null
        } else if (_authUid.value == null && !isAuthenticating) {
            _authUid.value = uid
        }
    }

    init {
        firebaseAuth.addAuthStateListener(authStateListener)
    }

    private fun eventsCollection(clubId: String = DEFAULT_CLUB_ID) =
        firestore.collection(COLLECTION_CLUBS)
            .document(clubId)
            .collection(COLLECTION_EVENTS)

    private fun registrationsCollection(eventId: String, clubId: String = DEFAULT_CLUB_ID) =
        eventsCollection(clubId)
            .document(eventId)
            .collection(COLLECTION_REGISTRATIONS)

    fun getCurrentFirebaseUserSnapshot(): User? {
        val current = firebaseAuth.currentUser ?: return null
        return User(
            id = current.uid,
            email = current.email.orEmpty(),
            fullName = current.displayName?.takeIf { it.isNotBlank() }
                ?: current.email?.substringBefore("@").orEmpty(),
            role = User.ROLE_MEMBER,
            isAdmin = false,
            initials = computeInitials(current.displayName ?: current.email.orEmpty()),
            isLoggedIn = true
        )
    }

    // User & Auth Flows
    val loggedInUser: Flow<User?> = _authUid.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(null)
        } else {
            observeUserProfile(uid)
        }
    }

    val clubName: Flow<String> = _authUid.flatMapLatest { uid ->
        if (uid == null) {
            flowOf("TechSphere")
        } else {
            callbackFlow {
                val registration = firestore.collection(COLLECTION_CLUBS)
                    .document(DEFAULT_CLUB_ID)
                    .addSnapshotListener { snapshot, _ ->
                        val name = snapshot?.getString("name")?.takeIf { it.isNotBlank() } ?: "TechSphere"
                        trySend(name)
                    }
                awaitClose { registration.remove() }
            }
        }
    }

    // Real-time Resource Flows (gated on authenticated user to satisfy security rules)
    val membersResource: Flow<Resource<List<Member>>> = _authUid.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(Resource.Success(emptyList()))
        } else {
            observeCollection(
                query = firestore.collection(COLLECTION_MEMBERS).orderBy("name", Query.Direction.ASCENDING),
                mapper = ::mapMember
            )
        }
    }

    val eventsResource: Flow<Resource<List<Event>>> = _authUid.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(Resource.Success(emptyList()))
        } else {
            observeCollection(
                query = eventsCollection(DEFAULT_CLUB_ID).orderBy("date", Query.Direction.DESCENDING),
                mapper = ::mapEvent
            )
        }
    }

    val tasksResource: Flow<Resource<List<Task>>> = _authUid.flatMapLatest { uid ->
        if (uid == null) {
            flowOf(Resource.Success(emptyList()))
        } else {
            observeCollection(
                query = firestore.collection(COLLECTION_TASKS).orderBy("dueDate", Query.Direction.ASCENDING),
                mapper = ::mapTask
            )
        }
    }

    val myRegistrationsResource: Flow<Resource<List<UserEventRegistration>>> = combine(
        _authUid,
        eventsResource
    ) { uid, eventsRes ->
        uid to eventsRes
    }.flatMapLatest { (uid, eventsRes) ->
        if (uid == null) {
            flowOf(Resource.Success(emptyList()))
        } else {
            when (eventsRes) {
                is Resource.Loading -> flowOf(Resource.Loading)
                is Resource.Error -> flowOf(Resource.Error(eventsRes.message))
                is Resource.Success -> {
                    val events = eventsRes.data
                    if (events.isEmpty()) {
                        flowOf(Resource.Success(emptyList()))
                    } else {
                        val registrationFlows = events.map { event ->
                            observeSingleRegistrationDoc(event.clubId, event.id, uid)
                                .map { reg -> reg?.let { UserEventRegistration(event, it) } }
                        }
                        combine(registrationFlows) { pairs ->
                            val activeAndCancelled = pairs.filterNotNull()
                                .sortedByDescending { it.registration.registeredAt }
                            Resource.Success(activeAndCancelled)
                        }
                    }
                }
            }
        }
    }

    // Convenience Data Flows
    val allMembers: Flow<List<Member>> = membersResource.map { res ->
        when (res) {
            is Resource.Success -> res.data
            is Resource.Error -> res.data.orEmpty()
            Resource.Loading -> emptyList()
        }
    }

    val memberCount: Flow<Int> = allMembers.map { it.size }

    val allEvents: Flow<List<Event>> = eventsResource.map { res ->
        when (res) {
            is Resource.Success -> res.data
            is Resource.Error -> res.data.orEmpty()
            Resource.Loading -> emptyList()
        }
    }

    val upcomingEvents: Flow<List<Event>> = allEvents.map { events ->
        events.filter { it.status.equals("Upcoming", ignoreCase = true) }
            .sortedBy { it.date }
    }

    val upcomingEventCount: Flow<Int> = upcomingEvents.map { it.size }

    val allTasks: Flow<List<Task>> = tasksResource.map { res ->
        when (res) {
            is Resource.Success -> res.data
            is Resource.Error -> res.data.orEmpty()
            Resource.Loading -> emptyList()
        }
    }

    val pendingTaskCount: Flow<Int> = allTasks.map { tasks ->
        tasks.count { it.status.equals("Pending", ignoreCase = true) }
    }

    val completedTaskCount: Flow<Int> = allTasks.map { tasks ->
        tasks.count { it.status.equals("Completed", ignoreCase = true) }
    }

    fun observeEventById(id: String, clubId: String = DEFAULT_CLUB_ID): Flow<Resource<Event?>> =
        _authUid.flatMapLatest { uid ->
            if (uid == null || id.isBlank()) {
                flowOf(Resource.Success(null))
            } else {
                callbackFlow {
                    trySend(Resource.Loading)
                    val registration = eventsCollection(clubId)
                        .document(id)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                trySend(Resource.Error(mapFirestoreError(error)))
                                return@addSnapshotListener
                            }
                            if (snapshot == null || !snapshot.exists()) {
                                trySend(Resource.Success(null))
                            } else {
                                trySend(Resource.Success(mapEvent(snapshot)))
                            }
                        }
                    awaitClose { registration.remove() }
                }
            }
        }

    fun observeMyRegistrationForEvent(
        eventId: String,
        clubId: String = DEFAULT_CLUB_ID
    ): Flow<Resource<EventRegistration?>> = _authUid.flatMapLatest { uid ->
        if (uid == null || eventId.isBlank()) {
            flowOf(Resource.Success(null))
        } else {
            callbackFlow {
                trySend(Resource.Loading)
                val registration = registrationsCollection(eventId, clubId)
                    .document(uid)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            trySend(Resource.Error(mapFirestoreError(error)))
                            return@addSnapshotListener
                        }
                        if (snapshot == null || !snapshot.exists()) {
                            trySend(Resource.Success(null))
                        } else {
                            trySend(Resource.Success(mapRegistration(snapshot)))
                        }
                    }
                awaitClose { registration.remove() }
            }
        }
    }

    fun observeEventParticipants(
        eventId: String,
        clubId: String = DEFAULT_CLUB_ID
    ): Flow<Resource<List<EventRegistration>>> = combine(_authUid, loggedInUser) { uid, user ->
        uid to user
    }.flatMapLatest { (uid, user) ->
        if (uid == null || eventId.isBlank() || user?.isOrganizer() != true) {
            flowOf(Resource.Success(emptyList()))
        } else {
            observeCollection(
                query = registrationsCollection(eventId, clubId)
                    .orderBy("registeredAt", Query.Direction.DESCENDING),
                mapper = ::mapRegistration
            )
        }
    }

    // Authentication Operations (Never store passwords in Firestore)
    suspend fun loginWithEmail(email: String, password: String): Result<User> {
        isAuthenticating = true
        return try {
            val authResult = firebaseAuth.signInWithEmailAndPassword(email, password).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Authentication succeeded but user is unavailable."))
            firebaseUser.getIdToken(true).await()
            val user = ensureUserProfile(firebaseUser, fallbackName = null)
            _authUid.value = firebaseUser.uid
            Result.success(user)
        } catch (e: Exception) {
            firebaseAuth.signOut()
            _authUid.value = null
            Result.failure(e)
        } finally {
            isAuthenticating = false
        }
    }

    suspend fun registerWithEmail(fullName: String, email: String, password: String): Result<User> {
        isAuthenticating = true
        return try {
            val authResult = firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Registration succeeded but user is unavailable."))

            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(fullName)
                .build()
            firebaseUser.updateProfile(profileUpdate).await()
            firebaseUser.getIdToken(true).await()

            val user = createInitialUserAndMemberProfile(firebaseUser, fullName)
            _authUid.value = firebaseUser.uid
            Result.success(user)
        } catch (e: Exception) {
            firebaseAuth.signOut()
            _authUid.value = null
            Result.failure(e)
        } finally {
            isAuthenticating = false
        }
    }

    fun logout() {
        firebaseAuth.signOut()
        _authUid.value = null
    }

    // Event Registration Operations (clubs/{clubId}/events/{eventId}/registrations/{studentUid})
    suspend fun registerForEvent(
        eventId: String,
        clubId: String = DEFAULT_CLUB_ID
    ): Result<Unit> = runFirestoreWrite {
        val currentUser = firebaseAuth.currentUser
            ?: throw IllegalStateException("Authentication required before registering for an event.")
        val uid = currentUser.uid
        val userDoc = firestore.collection(COLLECTION_USERS).document(uid).get().await()
        val studentName = userDoc.getString("fullName")?.takeIf { it.isNotBlank() }
            ?: currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.email?.substringBefore("@").orEmpty().ifBlank { "Club Member" }
        val studentEmail = userDoc.getString("email")?.takeIf { it.isNotBlank() }
            ?: currentUser.email.orEmpty()

        val eventRef = eventsCollection(clubId).document(eventId)
        val regRef = registrationsCollection(eventId, clubId).document(uid)

        firestore.runTransaction { transaction ->
            val eventSnap = transaction.get(eventRef)
            val event = if (eventSnap.exists()) mapEvent(eventSnap) else null
            val regSnap = transaction.get(regRef)
            val existingReg = if (regSnap.exists()) mapRegistration(regSnap) else null

            RegistrationValidator.validateRegistration(
                isAuthenticated = true,
                event = event,
                existingRegistration = existingReg
            ).getOrThrow()

            val currentCount = (eventSnap.getLong("registeredCount") ?: 0L).toInt()
            val regData = mapOf(
                "id" to uid,
                "clubId" to clubId,
                "eventId" to eventId,
                "studentUid" to uid,
                "studentName" to studentName,
                "studentEmail" to studentEmail,
                "registeredAt" to FieldValue.serverTimestamp(),
                "status" to EventRegistration.STATUS_REGISTERED
            )
            transaction.set(regRef, regData)
            transaction.update(eventRef, "registeredCount", currentCount + 1)
        }.await()
    }

    suspend fun cancelRegistration(
        eventId: String,
        clubId: String = DEFAULT_CLUB_ID
    ): Result<Unit> = runFirestoreWrite {
        val uid = firebaseAuth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required to cancel registration.")
        val eventRef = eventsCollection(clubId).document(eventId)
        val regRef = registrationsCollection(eventId, clubId).document(uid)

        firestore.runTransaction { transaction ->
            val eventSnap = transaction.get(eventRef)
            val event = if (eventSnap.exists()) mapEvent(eventSnap) else null
            val regSnap = transaction.get(regRef)
            val existingReg = if (regSnap.exists()) mapRegistration(regSnap) else null

            RegistrationValidator.validateCancellation(
                isAuthenticated = true,
                event = event,
                existingRegistration = existingReg
            ).getOrThrow()

            val currentCount = (eventSnap.getLong("registeredCount") ?: 0L).toInt()
            transaction.update(
                regRef,
                mapOf(
                    "status" to EventRegistration.STATUS_CANCELLED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            transaction.update(eventRef, "registeredCount", (currentCount - 1).coerceAtLeast(0))
        }.await()
    }

    suspend fun updateParticipantRegistrationStatus(
        eventId: String,
        studentUid: String,
        newStatus: String,
        clubId: String = DEFAULT_CLUB_ID
    ): Result<Unit> = runFirestoreWrite {
        val currentUser = requireOrganizerUser()
        val eventRef = eventsCollection(clubId).document(eventId)
        val regRef = registrationsCollection(eventId, clubId).document(studentUid)

        firestore.runTransaction { transaction ->
            val eventSnap = transaction.get(eventRef)
            val regSnap = transaction.get(regRef)
            if (!eventSnap.exists() || !regSnap.exists()) {
                throw IllegalArgumentException("Registration record not found.")
            }
            val currentStatus = regSnap.getString("status") ?: EventRegistration.STATUS_REGISTERED
            val wasActive = currentStatus.equals(EventRegistration.STATUS_REGISTERED, ignoreCase = true) ||
                currentStatus.equals(EventRegistration.STATUS_CHECKED_IN, ignoreCase = true)
            val willBeActive = newStatus.equals(EventRegistration.STATUS_REGISTERED, ignoreCase = true) ||
                newStatus.equals(EventRegistration.STATUS_CHECKED_IN, ignoreCase = true)

            val delta = when {
                wasActive && !willBeActive -> -1
                !wasActive && willBeActive -> 1
                else -> 0
            }

            transaction.update(
                regRef,
                mapOf(
                    "status" to newStatus,
                    "updatedBy" to currentUser.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (delta != 0) {
                val currentCount = (eventSnap.getLong("registeredCount") ?: 0L).toInt()
                transaction.update(eventRef, "registeredCount", (currentCount + delta).coerceAtLeast(0))
            }
        }.await()
    }

    // Member CRUD
    suspend fun insertMember(member: Member): Result<Unit> = runFirestoreWrite {
        requireOrganizerUser()
        val data = mapOf(
            "id" to member.id,
            "name" to member.name,
            "email" to member.email,
            "role" to User.normalizeRole(member.role),
            "initials" to member.initials,
            "status" to member.status,
            "joinedDate" to member.joinedDate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection(COLLECTION_MEMBERS).document(member.id).set(data).await()
    }

    suspend fun updateMember(member: Member): Result<Unit> = runFirestoreWrite {
        val currentUser = requireAuthenticatedUserProfile()
        val isSelf = member.id == currentUser.id
        if (!isSelf && !currentUser.isOrganizer()) {
            throw IllegalStateException("Only organizers can update other member profiles.")
        }

        val normalizedRole = User.normalizeRole(member.role)
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(member.id)
        val existingMemberDoc = memberRef.get().await()
        val existingRole = existingMemberDoc.getString("role") ?: User.ROLE_MEMBER

        // Never allow users to promote themselves or anyone without admin permission
        val effectiveRole = if (!isSelf && currentUser.isAdministrator()) normalizedRole else existingRole

        val data = mapOf(
            "id" to member.id,
            "name" to member.name,
            "email" to member.email,
            "role" to effectiveRole,
            "initials" to member.initials,
            "status" to member.status,
            "joinedDate" to member.joinedDate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        memberRef.set(data, SetOptions.merge()).await()

        // Only an authorized administrator can approve/provision organizer accounts in users/{uid}
        if (!isSelf && currentUser.isAdministrator()) {
            val userDoc = firestore.collection(COLLECTION_USERS).document(member.id).get().await()
            if (userDoc.exists()) {
                firestore.collection(COLLECTION_USERS).document(member.id)
                    .update(
                        mapOf(
                            "role" to effectiveRole,
                            "fullName" to member.name,
                            "initials" to member.initials,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
        }
    }

    suspend fun deleteMember(member: Member): Result<Unit> = runFirestoreWrite {
        requireOrganizerUser()
        firestore.collection(COLLECTION_MEMBERS).document(member.id).delete().await()
    }

    suspend fun getMemberById(id: String): Member? {
        return try {
            val doc = firestore.collection(COLLECTION_MEMBERS).document(id).get().await()
            if (doc.exists()) mapMember(doc) else null
        } catch (_: Exception) {
            null
        }
    }

    // Event CRUD (Organizer-only)
    suspend fun insertEvent(event: Event): Result<Unit> = runFirestoreWrite {
        val organizerUser = requireOrganizerUser()
        val clubId = event.clubId.ifBlank { DEFAULT_CLUB_ID }
        val eventWithCreator = event.copy(
            createdBy = event.createdBy.ifBlank { organizerUser.id },
            clubId = clubId,
            registeredCount = 0,
            isPublished = true
        )
        val data = mutableMapOf<String, Any?>(
            "id" to eventWithCreator.id,
            "clubId" to eventWithCreator.clubId,
            "title" to eventWithCreator.title,
            "description" to eventWithCreator.description,
            "date" to eventWithCreator.date,
            "time" to eventWithCreator.time,
            "venue" to eventWithCreator.venue,
            "category" to eventWithCreator.category,
            "organizer" to eventWithCreator.organizer,
            "expectedParticipants" to eventWithCreator.expectedParticipants,
            "registeredCount" to 0,
            "registrationDeadline" to eventWithCreator.registrationDeadline,
            "registrationDeadlineTimestamp" to parseDeadlineTimestamp(eventWithCreator.registrationDeadline),
            "isPublished" to eventWithCreator.isPublished,
            "status" to eventWithCreator.status,
            "createdBy" to eventWithCreator.createdBy,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        eventsCollection(clubId).document(eventWithCreator.id).set(data).await()
    }

    suspend fun updateEvent(event: Event): Result<Unit> = runFirestoreWrite {
        val organizerUser = requireOrganizerUser()
        val clubId = event.clubId.ifBlank { DEFAULT_CLUB_ID }
        val data = mapOf(
            "id" to event.id,
            "clubId" to clubId,
            "title" to event.title,
            "description" to event.description,
            "date" to event.date,
            "time" to event.time,
            "venue" to event.venue,
            "category" to event.category,
            "organizer" to event.organizer,
            "expectedParticipants" to event.expectedParticipants,
            "registrationDeadline" to event.registrationDeadline,
            "registrationDeadlineTimestamp" to parseDeadlineTimestamp(event.registrationDeadline),
            "isPublished" to event.isPublished,
            "status" to event.status,
            "createdBy" to event.createdBy.ifBlank { organizerUser.id },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        eventsCollection(clubId).document(event.id).set(data, SetOptions.merge()).await()
    }

    suspend fun deleteEvent(event: Event): Result<Unit> = deleteEventById(event.id, event.clubId)

    suspend fun deleteEventById(id: String, clubId: String = DEFAULT_CLUB_ID): Result<Unit> = runFirestoreWrite {
        requireOrganizerUser()
        eventsCollection(clubId).document(id).delete().await()
    }

    suspend fun getEventById(id: String, clubId: String = DEFAULT_CLUB_ID): Event? {
        return try {
            val doc = eventsCollection(clubId).document(id).get().await()
            if (doc.exists()) mapEvent(doc) else null
        } catch (_: Exception) {
            null
        }
    }

    // Task CRUD (Organizer-only for creation/deletion; assignee or organizer for status updates)
    suspend fun insertTask(task: Task): Result<Unit> = runFirestoreWrite {
        val organizerUser = requireOrganizerUser()
        val taskWithCreator = if (task.createdBy.isBlank()) task.copy(createdBy = organizerUser.id) else task
        firestore.collection(COLLECTION_TASKS).document(taskWithCreator.id)
            .set(taskToMap(taskWithCreator, isNew = true))
            .await()
    }

    suspend fun insertTasks(tasks: List<Task>): Result<Unit> = runFirestoreWrite {
        if (tasks.isEmpty()) return@runFirestoreWrite
        val organizerUser = requireOrganizerUser()
        val batch = firestore.batch()
        tasks.forEach { task ->
            val taskWithCreator = if (task.createdBy.isBlank()) task.copy(createdBy = organizerUser.id) else task
            val ref = firestore.collection(COLLECTION_TASKS).document(taskWithCreator.id)
            batch.set(ref, taskToMap(taskWithCreator, isNew = true))
        }
        batch.commit().await()
    }

    suspend fun updateTask(task: Task): Result<Unit> = runFirestoreWrite {
        val currentUser = requireAuthenticatedUserProfile()
        val taskWithCreator = if (task.createdBy.isBlank()) task.copy(createdBy = currentUser.id) else task
        firestore.collection(COLLECTION_TASKS).document(taskWithCreator.id)
            .set(taskToMap(taskWithCreator, isNew = false), SetOptions.merge())
            .await()
    }

    suspend fun deleteTask(task: Task): Result<Unit> = deleteTaskById(task.id)

    suspend fun deleteTaskById(id: String): Result<Unit> = runFirestoreWrite {
        requireOrganizerUser()
        firestore.collection(COLLECTION_TASKS).document(id).delete().await()
    }

    // Private Helpers
    private suspend fun requireAuthenticatedUserProfile(): User {
        val uid = firebaseAuth.currentUser?.uid
            ?: throw IllegalStateException("You must be signed in to perform this action.")
        val doc = firestore.collection(COLLECTION_USERS).document(uid).get().await()
        return if (doc.exists()) {
            mapUser(doc)
        } else {
            getCurrentFirebaseUserSnapshot()
                ?: throw IllegalStateException("User profile unavailable.")
        }
    }

    private suspend fun requireOrganizerUser(): User {
        val user = requireAuthenticatedUserProfile()
        if (!user.isOrganizer()) {
            throw IllegalStateException("Organizer role required for this action.")
        }
        return user
    }

    private fun observeSingleRegistrationDoc(
        clubId: String,
        eventId: String,
        studentUid: String
    ): Flow<EventRegistration?> = callbackFlow {
        val registration = registrationsCollection(eventId, clubId)
            .document(studentUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(mapRegistration(snapshot))
                } else {
                    trySend(null)
                }
            }
        awaitClose { registration.remove() }
    }

    private fun observeUserProfile(uid: String): Flow<User?> = callbackFlow {
        val registration = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(getCurrentFirebaseUserSnapshot())
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(mapUser(snapshot))
                } else {
                    trySend(getCurrentFirebaseUserSnapshot())
                }
            }
        awaitClose { registration.remove() }
    }

    private suspend fun ensureUserProfile(firebaseUser: FirebaseUser, fallbackName: String?): User {
        val userRef = firestore.collection(COLLECTION_USERS).document(firebaseUser.uid)
        val snapshot = userRef.get().await()
        return if (snapshot.exists()) {
            mapUser(snapshot)
        } else {
            val resolvedName = fallbackName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@").orEmpty().ifBlank { "Club Member" }
            createInitialUserAndMemberProfile(firebaseUser, resolvedName)
        }
    }

    private suspend fun createInitialUserAndMemberProfile(
        firebaseUser: FirebaseUser,
        fullName: String
    ): User {
        val email = firebaseUser.email.orEmpty()
        val initials = computeInitials(fullName)
        val today = LocalDate.now().toString()

        // Public registration always creates a least-privilege 'member' account.
        val user = User(
            id = firebaseUser.uid,
            email = email,
            fullName = fullName,
            role = User.ROLE_MEMBER,
            isAdmin = false,
            initials = initials,
            isLoggedIn = true
        )

        val userDoc = mapOf(
            "id" to user.id,
            "email" to user.email,
            "fullName" to user.fullName,
            "role" to User.ROLE_MEMBER,
            "isAdmin" to false,
            "initials" to user.initials,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        firestore.collection(COLLECTION_USERS).document(user.id).set(userDoc).await()

        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(user.id)
        val existingMember = memberRef.get().await()
        if (!existingMember.exists()) {
            val memberDoc = mapOf(
                "id" to user.id,
                "name" to user.fullName,
                "email" to user.email,
                "role" to User.ROLE_MEMBER,
                "initials" to user.initials,
                "status" to "Active",
                "joinedDate" to today,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            memberRef.set(memberDoc).await()
        }

        return user
    }

    private fun <T> observeCollection(
        query: Query,
        mapper: (DocumentSnapshot) -> T?
    ): Flow<Resource<List<T>>> = callbackFlow {
        trySend(Resource.Loading)
        val registration = query.addSnapshotListener { snapshots, error ->
            if (error != null) {
                trySend(Resource.Error(mapFirestoreError(error)))
                return@addSnapshotListener
            }
            val list = snapshots?.documents?.mapNotNull(mapper).orEmpty()
            trySend(Resource.Success(list))
        }
        awaitClose { registration.remove() }
    }

    private suspend inline fun runFirestoreWrite(crossinline block: suspend () -> Unit): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: FirebaseFirestoreException) {
            Result.failure(Exception(mapFirestoreError(e), e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapFirestoreError(error: FirebaseFirestoreException): String {
        return when (error.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied. Organizer or authorized role required."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Session expired. Please log in again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Network unavailable. Changes will sync when back online."
            else -> error.localizedMessage ?: "Firestore operation failed."
        }
    }

    private fun mapUser(doc: DocumentSnapshot): User {
        val fullName = doc.getString("fullName").orEmpty()
        val email = doc.getString("email").orEmpty()
        val role = User.normalizeRole(doc.getString("role"))
        val isAdmin = doc.getBoolean("isAdmin") ?: false
        val initials = doc.getString("initials")?.ifBlank { computeInitials(fullName.ifBlank { email }) }
            ?: computeInitials(fullName.ifBlank { email })
        return User(
            id = doc.id,
            email = email,
            fullName = fullName,
            role = role,
            isAdmin = isAdmin,
            initials = initials,
            isLoggedIn = true
        )
    }

    private fun mapMember(doc: DocumentSnapshot): Member? {
        val name = doc.getString("name").orEmpty()
        if (name.isBlank()) return null
        val initials = doc.getString("initials")?.ifBlank { computeInitials(name) }
            ?: computeInitials(name)
        return Member(
            id = doc.id,
            name = name,
            email = doc.getString("email").orEmpty(),
            role = User.normalizeRole(doc.getString("role")),
            initials = initials,
            status = doc.getString("status")?.ifBlank { "Active" } ?: "Active",
            joinedDate = doc.getString("joinedDate")?.ifBlank { "2026-01-15" } ?: "2026-01-15"
        )
    }

    private fun mapEvent(doc: DocumentSnapshot): Event? {
        val title = doc.getString("title").orEmpty()
        if (title.isBlank()) return null
        val participantsLong = doc.getLong("expectedParticipants") ?: 0L
        val registeredLong = doc.getLong("registeredCount") ?: 0L
        return Event(
            id = doc.id,
            title = title,
            description = doc.getString("description").orEmpty(),
            date = doc.getString("date").orEmpty(),
            time = doc.getString("time").orEmpty(),
            venue = doc.getString("venue").orEmpty(),
            category = doc.getString("category").orEmpty(),
            organizer = doc.getString("organizer").orEmpty(),
            expectedParticipants = participantsLong.toInt(),
            status = doc.getString("status")?.ifBlank { "Upcoming" } ?: "Upcoming",
            createdBy = doc.getString("createdBy").orEmpty(),
            clubId = doc.getString("clubId")?.ifBlank { DEFAULT_CLUB_ID } ?: DEFAULT_CLUB_ID,
            registeredCount = registeredLong.toInt(),
            registrationDeadline = doc.getString("registrationDeadline").orEmpty(),
            isPublished = doc.getBoolean("isPublished") ?: true
        )
    }

    private fun mapRegistration(doc: DocumentSnapshot): EventRegistration? {
        val studentUid = doc.getString("studentUid")?.ifBlank { doc.id } ?: doc.id
        if (studentUid.isBlank()) return null
        val timestampMillis = doc.getTimestamp("registeredAt")?.toDate()?.time
            ?: doc.getLong("registeredAt")
            ?: 0L
        return EventRegistration(
            id = doc.id,
            clubId = doc.getString("clubId")?.ifBlank { DEFAULT_CLUB_ID } ?: DEFAULT_CLUB_ID,
            eventId = doc.getString("eventId").orEmpty(),
            studentUid = studentUid,
            studentName = doc.getString("studentName").orEmpty(),
            studentEmail = doc.getString("studentEmail").orEmpty(),
            registeredAt = timestampMillis,
            status = doc.getString("status")?.ifBlank { EventRegistration.STATUS_REGISTERED }
                ?: EventRegistration.STATUS_REGISTERED
        )
    }

    private fun mapTask(doc: DocumentSnapshot): Task? {
        val title = doc.getString("title").orEmpty()
        if (title.isBlank()) return null
        return Task(
            id = doc.id,
            title = title,
            description = doc.getString("description").orEmpty(),
            assignedMemberId = doc.getString("assignedMemberId").orEmpty(),
            assignedMemberName = doc.getString("assignedMemberName").orEmpty(),
            dueDate = doc.getString("dueDate").orEmpty(),
            priority = doc.getString("priority")?.ifBlank { "Medium" } ?: "Medium",
            status = doc.getString("status")?.ifBlank { "Pending" } ?: "Pending",
            eventId = doc.getString("eventId"),
            createdBy = doc.getString("createdBy").orEmpty()
        )
    }

    private fun taskToMap(task: Task, isNew: Boolean): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "id" to task.id,
            "title" to task.title,
            "description" to task.description,
            "assignedMemberId" to task.assignedMemberId,
            "assignedMemberName" to task.assignedMemberName,
            "dueDate" to task.dueDate,
            "priority" to task.priority,
            "status" to task.status,
            "eventId" to task.eventId,
            "createdBy" to task.createdBy,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isNew) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    private fun parseDeadlineTimestamp(deadline: String): Timestamp? {
        val trimmed = deadline.trim()
        if (trimmed.isBlank()) return null
        return try {
            val endOfDay = LocalDate.parse(trimmed).atTime(23, 59, 59).toInstant(ZoneOffset.UTC)
            Timestamp(Date.from(endOfDay))
        } catch (_: Exception) {
            null
        }
    }

    private fun computeInitials(name: String): String {
        return name.trim()
            .split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
            .ifEmpty { "CT" }
    }
}
