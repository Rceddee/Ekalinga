package com.capstone.ekalinga.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.capstone.ekalinga.data.model.FamilyMember
import com.capstone.ekalinga.data.model.FamilyNotification
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {

    @Query("SELECT * FROM family_members WHERE seniorUserId = :seniorId")
    fun getFamilyMembers(seniorId: String): Flow<List<FamilyMember>>

    @Query("SELECT * FROM family_members WHERE seniorUserId = :seniorId AND id = :memberId LIMIT 1")
    suspend fun getFamilyMember(seniorId: String, memberId: String): FamilyMember?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFamilyMember(member: FamilyMember)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFamilyMembers(members: List<FamilyMember>)

    @Update
    suspend fun updateFamilyMember(member: FamilyMember)

    @Query("DELETE FROM family_members WHERE id = :id")
    suspend fun deleteFamilyMemberById(id: String)

    @Query("DELETE FROM family_members WHERE id = :id AND seniorUserId = :seniorId")
    suspend fun deleteFamilyMember(id: String, seniorId: String)

    @Query("DELETE FROM family_members WHERE seniorUserId = :seniorId")
    suspend fun deleteFamilyMembersForSenior(seniorId: String)

    @Transaction
    suspend fun replaceFamilyMembersForSenior(seniorId: String, members: List<FamilyMember>) {
        deleteFamilyMembersForSenior(seniorId)
        if (members.isNotEmpty()) insertFamilyMembers(members)
    }

    @Query("SELECT * FROM family_notifications WHERE seniorUserId = :seniorId ORDER BY timestamp DESC")
    fun getFamilyNotifications(seniorId: String): Flow<List<FamilyNotification>>

    @Query("DELETE FROM family_notifications WHERE seniorUserId = :seniorId")
    suspend fun deleteFamilyNotificationsForSenior(seniorId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: FamilyNotification)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<FamilyNotification>)

    @Transaction
    suspend fun replaceFamilyNotificationsForSenior(
        seniorId: String,
        notifications: List<FamilyNotification>
    ) {
        deleteFamilyNotificationsForSenior(seniorId)
        if (notifications.isNotEmpty()) insertNotifications(notifications)
    }
}
