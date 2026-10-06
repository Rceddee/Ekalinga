package com.capstone.ekalinga.data.repository

import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

data class FamilyInvite(val code: String, val expiresAtMillis: Long)
data class LinkedSeniorSummary(val senior: User, val access: FamilyMember)

@Singleton
class FamilyInviteRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    suspend fun createInvite(
        senior: User,
        canAccessSOS: Boolean,
        canAccessPrescriptions: Boolean,
        canAccessMessages: Boolean,
        canAccessAppointments: Boolean
    ): Result<FamilyInvite> = runCatching {
        require(senior.id.isNotBlank() && senior.role == "SENIOR") {
            "Only a senior account can create a family invite."
        }
        val code = generateInviteCode()
        val expiresAt = System.currentTimeMillis() + INVITE_TTL_MILLIS
        firestore.collection(INVITES)
            .document(code)
            .set(
                mapOf(
                    "seniorUid" to senior.id,
                    "seniorName" to senior.name,
                    "seniorPhotoUrl" to senior.photoUrl,
                    "canAccessSOS" to canAccessSOS,
                    "canAccessPrescriptions" to canAccessPrescriptions,
                    "canAccessMessages" to canAccessMessages,
                    "canAccessAppointments" to canAccessAppointments,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to Timestamp(Date(expiresAt)),
                    "used" to false,
                    "redeemedByUid" to ""
                )
            ).await()
        FamilyInvite(code, expiresAt)
    }.rethrowCancellation()

    suspend fun redeemInvite(caregiver: User, rawCode: String): Result<LinkedSeniorSummary> =
        runCatching {
            require(caregiver.id.isNotBlank() && caregiver.role == "FAMILY") {
                "Only a family account can redeem an invite."
            }
            val code = normalizeInviteCode(rawCode)
            require(code.isNotEmpty()) { "Enter a valid one-time invite code." }

            val inviteReference = firestore.collection(INVITES).document(code)
            val inviteSnapshot = inviteReference.get().await()
            require(inviteSnapshot.exists()) {
                "That invite code is invalid, expired, or already used."
            }
            val invite = inviteSnapshot.data
                ?: throw IllegalStateException("The invite could not be read.")
            val seniorId = invite["seniorUid"] as? String
                ?: throw IllegalStateException("The invite is invalid.")
            val seniorName = invite["seniorName"] as? String ?: ""
            val seniorPhotoUrl = invite["seniorPhotoUrl"] as? String ?: ""
            val expiresAt = invite["expiresAt"] as? Timestamp
                ?: throw IllegalStateException("The invite is invalid.")
            require(expiresAt.toDate().time > System.currentTimeMillis() && invite["used"] == false) {
                "That invite code is invalid, expired, or already used."
            }
            val caregiverReference = firestore.collection(USERS).document(caregiver.id)
            val membershipReference = firestore.collection(USERS)
                .document(seniorId)
                .collection(FAMILY_MEMBERS)
                .document(caregiver.id)
            val summaryReference = firestore.collection(USERS)
                .document(seniorId)
                .collection(FAMILY_SUMMARIES)
                .document(caregiver.id)
            val membership = FamilyMember(
                id = caregiver.id,
                seniorUserId = seniorId,
                name = caregiver.name,
                relationship = "Family",
                accessLevel = "Full Access",
                avatarInitials = caregiver.getInitials(),
                lastActive = "Linked just now",
                canAccessSOS = invite["canAccessSOS"] as? Boolean ?: false,
                canAccessPrescriptions = invite["canAccessPrescriptions"] as? Boolean ?: false,
                canAccessMessages = invite["canAccessMessages"] as? Boolean ?: false,
                canAccessAppointments = invite["canAccessAppointments"] as? Boolean ?: false,
                isPrimary = true
            )

            firestore.runBatch { batch ->
                batch.update(
                    inviteReference,
                    mapOf(
                        "used" to true,
                        "redeemedByUid" to caregiver.id,
                        "redeemedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    membershipReference,
                    membership.toFirestoreMap() + ("inviteCode" to code)
                )
                batch.set(
                    summaryReference,
                    mapOf(
                        "name" to seniorName,
                        "photoUrl" to seniorPhotoUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    caregiverReference,
                    mapOf(
                        "linkedSeniorId" to seniorId,
                        "linkedSeniorName" to seniorName,
                        "linkedSeniorPhotoUrl" to seniorPhotoUrl
                    )
                )
            }.await()
            Unit

            LinkedSeniorSummary(
                senior = User(
                    id = seniorId,
                    name = seniorName,
                    photoUrl = seniorPhotoUrl,
                    role = "SENIOR"
                ),
                access = membership
            )
        }.rethrowCancellation()

    suspend fun getLinkedSeniorSummary(
        seniorId: String,
        caregiverId: String
    ): Result<LinkedSeniorSummary> = runCatching {
        val seniorReference = firestore.collection(USERS).document(seniorId)
        val summarySnapshot = seniorReference.collection(FAMILY_SUMMARIES)
            .document(caregiverId)
            .get()
            .await()
        require(summarySnapshot.exists()) {
            "Family access is no longer active. Ask the senior to link your account again."
        }
        val memberSnapshot = seniorReference.collection(FAMILY_MEMBERS)
            .document(caregiverId)
            .get()
            .await()
        require(memberSnapshot.exists()) {
            "Family access is no longer active. Ask the senior to link your account again."
        }
        val summary = summarySnapshot.data.orEmpty()
        val member = memberSnapshot.toObject(FamilyMember::class.java)
            ?: throw IllegalStateException("Family permissions could not be loaded.")
        LinkedSeniorSummary(
            senior = User(
                id = seniorId,
                name = summary["name"] as? String ?: "",
                photoUrl = summary["photoUrl"] as? String ?: "",
                role = "SENIOR"
            ),
            access = member
        )
    }.rethrowCancellation()

    suspend fun revokeMember(seniorId: String, memberId: String): Result<Unit> = runCatching {
        val seniorReference = firestore.collection(USERS).document(seniorId)
        val caregiverReference = firestore.collection(USERS).document(memberId)
        firestore.runBatch { batch ->
            batch.delete(seniorReference.collection(FAMILY_MEMBERS).document(memberId))
            batch.delete(seniorReference.collection(FAMILY_SUMMARIES).document(memberId))
            batch.update(
                caregiverReference,
                mapOf(
                    "linkedSeniorId" to "",
                    "linkedSeniorName" to "",
                    "linkedSeniorPhotoUrl" to ""
                )
            )
        }.await()
        Unit
    }.rethrowCancellation()

    private fun normalizeInviteCode(value: String): String =
        value.uppercase().filterNot(Char::isWhitespace).filterNot { it == '-' }
            .takeIf { it.matches(Regex("^[${CODE_ALPHABET}]{${INVITE_CODE_LENGTH}}$")) }
            .orEmpty()

    private fun generateInviteCode(): String = buildString(INVITE_CODE_LENGTH) {
        repeat(INVITE_CODE_LENGTH) {
            append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
        }
    }

    private fun FamilyMember.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "seniorUserId" to seniorUserId,
        "name" to name,
        "relationship" to relationship,
        "phoneNumber" to phoneNumber,
        "lastActive" to lastActive,
        "accessLevel" to accessLevel,
        "avatarInitials" to avatarInitials,
        "canAccessSOS" to canAccessSOS,
        "canAccessPrescriptions" to canAccessPrescriptions,
        "canAccessMessages" to canAccessMessages,
        "canAccessAppointments" to canAccessAppointments,
        "isPrimary" to isPrimary
    )

    private fun <T> Result<T>.rethrowCancellation(): Result<T> {
        exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return this
    }

    companion object {
        private const val USERS = "users"
        private const val INVITES = "familyInvites"
        private const val FAMILY_MEMBERS = "familyMembers"
        private const val FAMILY_SUMMARIES = "familySummaries"
        private const val INVITE_TTL_MILLIS = 15 * 60 * 1000L
        private const val INVITE_CODE_LENGTH = 20
        private const val CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        private val random = SecureRandom()
    }
}
