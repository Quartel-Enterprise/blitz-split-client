package com.quare.blitzsplit.core.groups.data.mapper

import com.quare.blitzsplit.core.groups.data.dto.GroupDto
import com.quare.blitzsplit.core.groups.data.dto.GroupMemberDto
import com.quare.blitzsplit.core.groups.data.dto.MemberPhotoDto
import com.quare.blitzsplit.core.groups.domain.model.CategorySplit
import com.quare.blitzsplit.core.groups.domain.model.Group
import com.quare.blitzsplit.core.groups.domain.model.GroupDefaultSplit
import com.quare.blitzsplit.core.groups.domain.model.GroupMember
import com.quare.blitzsplit.core.groups.domain.model.GroupReminder
import com.quare.blitzsplit.core.groups.domain.model.ReminderKind
import com.quare.blitzsplit.core.groups.domain.model.SimplifyDebtsChange
import com.quare.blitzsplit.core.groups.domain.model.SimplifyDebtsPair
import com.quare.blitzsplit.core.model.AvatarColor
import com.quare.blitzsplit.core.model.DefaultSplitMode
import com.quare.blitzsplit.core.model.GroupCurrency
import com.quare.blitzsplit.core.model.GroupShape
import com.quare.blitzsplit.core.model.GroupType
import com.quare.blitzsplit.core.model.ProfilePhoto
import com.quare.blitzsplit.core.provider.room.entity.GroupEntity
import com.quare.blitzsplit.core.provider.room.entity.GroupMemberEntity
import com.quare.blitzsplit.core.provider.room.entity.MemberPhotoEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupMapperImplTest {
    private val mapper = GroupMapperImpl()

    @Test
    fun `GIVEN members of two groups interleaved WHEN mapping to the domain THEN each gets its own in order`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"), groupEntity(id = "group-2"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                groupId = "group-1",
            ),
            memberEntity(
                id = "m-2",
                groupId = "group-2",
            ),
            memberEntity(
                id = "m-3",
                groupId = "group-1",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = groups,
            members = members,
            photos = emptyList(),
            myPhotoUrl = null,
        )

        // Then
        assertEquals(listOf("group-1", "group-2"), mapped.map { it.id })
        assertEquals(listOf("m-1", "m-3"), mapped[0].members.map { it.id })
        assertEquals(listOf("m-2"), mapped[1].members.map { it.id })
    }

    @Test
    fun `GIVEN a group without members WHEN mapping to the domain THEN it has none`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                groupId = "group-2",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = groups,
            members = members,
            photos = emptyList(),
            myPhotoUrl = null,
        )

        // Then
        assertEquals(emptyList(), mapped.single().members)
    }

    @Test
    fun `GIVEN known codes WHEN mapping to the domain THEN reads the type color and currency`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                type = "home",
                color = "peach",
                currency = "EUR",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals("Viagem Floripa", mapped.name)
        assertEquals(GroupType.HOME, mapped.type)
        assertEquals(AvatarColor.PEACH, mapped.color)
        assertEquals(GroupCurrency.EUR, mapped.currency)
    }

    @Test
    fun `GIVEN a type this version does not know WHEN mapping to the domain THEN reads it as other`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                type = "wedding",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(GroupType.OTHER, mapped.type)
    }

    @Test
    fun `GIVEN a color this version does not know WHEN mapping to the domain THEN reads it as the default color`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                color = "magenta",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(AvatarColor.default, mapped.color)
    }

    @Test
    fun `GIVEN a currency this version does not know WHEN mapping to the domain THEN reads it as dollars`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                currency = "XYZ",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(GroupCurrency.USD, mapped.currency)
    }

    @Test
    fun `GIVEN an unknown member color WHEN mapping to the domain THEN reads it as the default color`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                avatarColor = "magenta",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(AvatarColor.default, mapped.members.single().avatarColor)
    }

    @Test
    fun `GIVEN a stored member WHEN mapping to the domain THEN keeps its name and color`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                name = "Ana",
                avatarColor = "green",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(
            GroupMember(
                id = "m-1",
                name = "Ana",
                avatarColor = AvatarColor.GREEN,
                isMe = false,
                hasJoined = false,
                userId = null,
                inviteCode = null,
                photoUrl = null,
            ),
            mapped.members.single(),
        )
    }

    @Test
    fun `GIVEN this device user before any account WHEN mapping to the domain THEN is me and has joined`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = true,
                userId = null,
            ),
        )

        // When
        val member = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()
            .members
            .single()

        // Then
        assertTrue(member.isMe)
        assertTrue(member.hasJoined)
    }

    @Test
    fun `GIVEN another member with an account WHEN mapping to the domain THEN is not me but has joined`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = false,
                userId = "user-2",
            ),
        )

        // When
        val member = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()
            .members
            .single()

        // Then
        assertFalse(member.isMe)
        assertTrue(member.hasJoined)
    }

    @Test
    fun `GIVEN a member that is just a name WHEN mapping to the domain THEN has not joined`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = false,
                userId = null,
            ),
        )

        // When
        val member = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()
            .members
            .single()

        // Then
        assertFalse(member.hasJoined)
    }

    @Test
    fun `GIVEN a group pending sync WHEN mapping to the domain THEN is pending`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                pendingSync = true,
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertTrue(mapped.isPending)
    }

    @Test
    fun `GIVEN a synced group with a pending member WHEN mapping to the domain THEN is pending`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                pendingSync = false,
            ),
        )
        val members = listOf(
            memberEntity(
                id = "m-1",
                pendingSync = true,
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertTrue(mapped.isPending)
    }

    @Test
    fun `GIVEN a synced group and synced members WHEN mapping to the domain THEN is not pending`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                pendingSync = false,
            ),
        )
        val members = listOf(
            memberEntity(
                id = "m-1",
                pendingSync = false,
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertFalse(mapped.isPending)
    }

    @Test
    fun `GIVEN a new group WHEN mapping it to an entity THEN it is pending with no owner and no creator yet`() {
        // Given
        val createdAt = 1_000L

        // When
        val entity = mapper.toEntity(
            group = newGroup,
            createdAt = createdAt,
            ownerUserId = null,
        )

        // Then
        assertEquals(
            GroupEntity(
                id = "group-1",
                name = "Viagem Floripa",
                type = "trip",
                color = "peach",
                currency = "BRL",
                createdBy = null,
                addedAt = 1_000L,
                updatedAt = 1_000L,
                pendingSync = true,
                ownerUserId = null,
                inviteCode = null,
                defaultSplit = null,
                splitIncomes = null,
                shape = "square",
                photoUrl = null,
                pendingPhoto = null,
                simplifyDebts = false,
                simplifyDebtsAt = 0L,
                simplifyDebtsBy = null,
                simplifyDebtsChange = null,
                simplifyDebtsPending = false,
                simplifyDebtsConflictBy = null,
                isOnServer = false,
                reminderEnabled = true,
                reminderKind = "weekly",
                reminderDay = 1,
                reminderMinute = 600,
                reminderDismissedAt = 0L,
                reminderUpdatedAt = createdAt,
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN three new members WHEN mapping them THEN each is added a millisecond after the previous`() {
        // Given
        val createdAt = 1_000L

        // When
        val entities = mapper.toMemberEntities(
            group = newGroup,
            createdAt = createdAt,
            ownerUserId = null,
        )

        // Then
        assertEquals(listOf("m-1", "m-2", "m-3"), entities.map { it.id })
        assertEquals(listOf(1_000L, 1_001L, 1_002L), entities.map { it.addedAt })
    }

    @Test
    fun `GIVEN a new group WHEN mapping its members THEN they are pending in the group without accounts`() {
        // Given
        val createdAt = 1_000L

        // When
        val entities = mapper.toMemberEntities(
            group = newGroup,
            createdAt = createdAt,
            ownerUserId = null,
        )

        // Then
        assertTrue(entities.all { it.groupId == "group-1" })
        assertTrue(entities.all { it.pendingSync })
        assertTrue(entities.all { it.userId == null })
        assertEquals(listOf(true, false, false), entities.map { it.isMe })
        assertEquals(listOf("Pierre", "Ana", "Bruno"), entities.map { it.name })
        assertEquals(listOf("lilac", "green", "sand"), entities.map { it.avatarColor })
    }

    @Test
    fun `GIVEN a new group of an account WHEN mapping it to an entity THEN that account owns and created it`() {
        // Given
        val ownerUserId = "user-1"

        // When
        val entity = mapper.toEntity(
            group = newGroup,
            createdAt = 1_000L,
            ownerUserId = ownerUserId,
        )

        // Then
        assertEquals("user-1", entity.ownerUserId)
        assertEquals("user-1", entity.createdBy)
        assertTrue(entity.pendingSync)
    }

    @Test
    fun `GIVEN a new group of an account WHEN mapping its members THEN only the creator carries that account`() {
        // Given
        val ownerUserId = "user-1"

        // When
        val entities = mapper.toMemberEntities(
            group = newGroup,
            createdAt = 1_000L,
            ownerUserId = ownerUserId,
        )

        // Then
        assertEquals(listOf("user-1", null, null), entities.map { it.userId })
        assertEquals(listOf(true, false, false), entities.map { it.isMe })
        assertTrue(entities.all { it.pendingSync })
    }

    @Test
    fun `GIVEN a contact picked with their account WHEN mapping the new members THEN that member carries it`() {
        // Given
        val group = newGroup.copy(
            members = newGroup.members.mapIndexed { index, member ->
                if (index == 1) {
                    member.copy(
                        userId = "carla",
                        hasJoined = true,
                    )
                } else {
                    member
                }
            },
        )

        // When
        val entities = mapper.toMemberEntities(
            group = group,
            createdAt = 1_000L,
            ownerUserId = "user-1",
        )

        // Then
        assertEquals(listOf("user-1", "carla", null), entities.map { it.userId })
    }

    @Test
    fun `GIVEN a group with its creator WHEN mapping it to a DTO THEN keeps that creator`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            createdBy = "user-2",
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals("user-2", dto.createdBy)
    }

    @Test
    fun `GIVEN a group without a creator WHEN mapping it to a DTO THEN the syncing user is the creator`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            createdBy = null,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals("user-1", dto.createdBy)
    }

    @Test
    fun `GIVEN a stored group WHEN mapping it to a DTO THEN carries its fields`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            type = "event",
            color = "sand",
            currency = "ARS",
            addedAt = 5L,
            updatedAt = 9L,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(
            GroupDto(
                id = "group-1",
                createdBy = "user-1",
                name = "Viagem Floripa",
                type = "event",
                color = "sand",
                currency = "ARS",
                addedAt = 5L,
                updatedAt = 9L,
                inviteCode = null,
                defaultSplit = null,
                shape = null,
                photoUrl = null,
                simplifyDebts = false,
                simplifyDebtsAt = 0L,
                simplifyDebtsBy = null,
                simplifyDebtsChange = null,
                reminderEnabled = true,
                reminderKind = "weekly",
                reminderDay = 1,
                reminderMinute = 600,
                reminderUpdatedAt = 0L,
            ),
            dto,
        )
    }

    @Test
    fun `GIVEN the member of this device user WHEN mapping it to a DTO THEN carries its fields`() {
        // Given
        val entity = memberEntity(
            id = "m-1",
            name = "Ana",
            avatarColor = "green",
            userId = "user-2",
            isMe = true,
            addedAt = 3L,
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertEquals(
            GroupMemberDto(
                id = "m-1",
                groupId = "group-1",
                userId = "user-2",
                name = "Ana",
                avatarColor = "green",
                addedAt = 3L,
                updatedAt = 1L,
                inviteCode = null,
            ),
            dto,
        )
    }

    @Test
    fun `GIVEN a group from the server WHEN mapping it to an entity THEN it is synced and owned by the syncing user`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals(
            GroupEntity(
                id = "group-1",
                name = "Viagem Floripa",
                type = "trip",
                color = "blue",
                currency = "BRL",
                createdBy = "user-2",
                addedAt = 1L,
                updatedAt = 7L,
                pendingSync = false,
                ownerUserId = "user-1",
                inviteCode = null,
                defaultSplit = null,
                splitIncomes = null,
                shape = null,
                photoUrl = null,
                pendingPhoto = null,
                simplifyDebts = false,
                simplifyDebtsAt = 0L,
                simplifyDebtsBy = null,
                simplifyDebtsChange = null,
                simplifyDebtsPending = false,
                simplifyDebtsConflictBy = null,
                isOnServer = true,
                reminderEnabled = true,
                reminderKind = "weekly",
                reminderDay = 1,
                reminderMinute = 600,
                reminderDismissedAt = 0L,
                reminderUpdatedAt = 0L,
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN the syncing user as a member on the server WHEN mapping it to an entity THEN is me`() {
        // Given
        val dto = memberDto(
            id = "m-1",
            userId = "user-1",
        )

        // When
        val entity = mapper.toEntity(dto, userId = "user-1")

        // Then
        assertTrue(entity.isMe)
        assertEquals("user-1", entity.userId)
        assertFalse(entity.pendingSync)
    }

    @Test
    fun `GIVEN another user as a member on the server WHEN mapping it to an entity THEN is not me`() {
        // Given
        val dto = memberDto(
            id = "m-1",
            userId = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, userId = "user-1")

        // Then
        assertFalse(entity.isMe)
        assertEquals("user-2", entity.userId)
    }

    @Test
    fun `GIVEN a member on the server that is just a name WHEN mapping it to an entity THEN is not me`() {
        // Given
        val dto = memberDto(
            id = "m-1",
            userId = null,
        )

        // When
        val entity = mapper.toEntity(dto, userId = "user-1")

        // Then
        assertFalse(entity.isMe)
    }

    @Test
    fun `GIVEN a member on the server WHEN mapping it to an entity THEN carries its fields synced`() {
        // Given
        val dto = memberDto(
            id = "m-1",
            userId = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, userId = "user-1")

        // Then
        assertEquals(
            GroupMemberEntity(
                id = "m-1",
                groupId = "group-1",
                name = "Ana",
                avatarColor = "green",
                userId = "user-2",
                isMe = false,
                addedAt = 2L,
                updatedAt = 8L,
                pendingSync = false,
                isRemoved = false,
                inviteCode = null,
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN a stored group with an invite code WHEN mapping to the domain THEN carries the code`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                inviteCode = "aB3dE5gH",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals("aB3dE5gH", mapped.inviteCode)
    }

    @Test
    fun `GIVEN a stored group without an invite code WHEN mapping to the domain THEN has no code`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertNull(mapped.inviteCode)
    }

    @Test
    fun `GIVEN a group from the server with its invite code WHEN mapping it to an entity THEN keeps the code`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
            inviteCode = "aB3dE5gH",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals("aB3dE5gH", entity.inviteCode)
    }

    @Test
    fun `GIVEN a group that already has an invite code WHEN mapping it to an entity THEN keeps the code`() {
        // Given
        val group = newGroup.copy(inviteCode = "aB3dE5gH")

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = "user-1",
        )

        // Then
        assertEquals("aB3dE5gH", entity.inviteCode)
    }

    @Test
    fun `GIVEN a stored group with an invite code WHEN mapping it to a DTO THEN sends no code`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            inviteCode = "aB3dE5gH",
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertNull(dto.inviteCode)
    }

    @Test
    fun `GIVEN a new group with its code WHEN mapping it to an entity THEN keeps it and is not on the server`() {
        // Given
        val group = newGroup.copy(inviteCode = "DevCode1")

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertEquals("DevCode1", entity.inviteCode)
        assertFalse(entity.isOnServer)
    }

    @Test
    fun `GIVEN a group not on the server yet with its code WHEN mapping it to a DTO THEN sends that code`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            pendingSync = true,
            inviteCode = "DevCode1",
            isOnServer = false,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals("DevCode1", dto.inviteCode)
    }

    @Test
    fun `GIVEN an older version group without a code not on the server WHEN mapping it to a DTO THEN sends none`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            pendingSync = true,
            inviteCode = null,
            isOnServer = false,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertNull(dto.inviteCode)
    }

    @Test
    fun `GIVEN a group on the server edited here WHEN mapping it to a DTO THEN sends no code`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            pendingSync = true,
            inviteCode = "SrvCode1",
            isOnServer = true,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertNull(dto.inviteCode)
    }

    @Test
    fun `GIVEN a group from the server without a code WHEN mapping it to an entity THEN it is on the server`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
            inviteCode = null,
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertTrue(entity.isOnServer)
    }

    @Test
    fun `GIVEN a member removed here WHEN mapping to the domain THEN the group no longer shows them`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(id = "m-1"),
            memberEntity(
                id = "m-2",
                pendingSync = true,
                isRemoved = true,
            ),
            memberEntity(id = "m-3"),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(listOf("m-1", "m-3"), mapped.members.map { it.id })
    }

    @Test
    fun `GIVEN a synced group with only a removal not up yet WHEN mapping to the domain THEN is pending`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                pendingSync = false,
            ),
        )
        val members = listOf(
            memberEntity(
                id = "m-1",
                pendingSync = false,
            ),
            memberEntity(
                id = "m-2",
                pendingSync = true,
                isRemoved = true,
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertTrue(mapped.isPending)
        assertEquals(listOf("m-1"), mapped.members.map { it.id })
    }

    @Test
    fun `GIVEN a person added to a group WHEN mapping them THEN pending with no account and not removed`() {
        // Given
        val member = GroupMember(
            id = "m-4",
            name = "Carla",
            avatarColor = AvatarColor.SAND,
            isMe = false,
            hasJoined = false,
            userId = null,
            inviteCode = null,
            photoUrl = null,
        )

        // When
        val entity = mapper.toMemberEntity(
            groupId = "group-1",
            member = member,
            addedAt = 5_000L,
        )

        // Then
        assertEquals(
            GroupMemberEntity(
                id = "m-4",
                groupId = "group-1",
                name = "Carla",
                avatarColor = "sand",
                userId = null,
                isMe = false,
                addedAt = 5_000L,
                updatedAt = 5_000L,
                pendingSync = true,
                isRemoved = false,
                inviteCode = null,
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN a new group WHEN mapping its members THEN none of them is removed`() {
        // Given
        val createdAt = 1_000L

        // When
        val entities = mapper.toMemberEntities(
            group = newGroup,
            createdAt = createdAt,
            ownerUserId = "user-1",
        )

        // Then
        assertTrue(entities.none { it.isRemoved })
    }

    @Test
    fun `GIVEN a member on the server with its invite code WHEN mapping it to an entity THEN keeps the code`() {
        // Given
        val dto = memberDto(
            id = "m-1",
            userId = null,
            inviteCode = "Xy7kQ2",
        )

        // When
        val entity = mapper.toEntity(dto, userId = "user-1")

        // Then
        assertEquals("Xy7kQ2", entity.inviteCode)
    }

    @Test
    fun `GIVEN a stored member with an invite code WHEN mapping to the domain THEN the member carries the code`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(
            memberEntity(
                id = "m-1",
                inviteCode = "Xy7kQ2",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals("Xy7kQ2", mapped.members.single().inviteCode)
    }

    @Test
    fun `GIVEN a stored member without an invite code WHEN mapping to the domain THEN the member has no code`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))
        val members = listOf(memberEntity(id = "m-1"))

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertNull(mapped.members.single().inviteCode)
    }

    @Test
    fun `GIVEN a stored member with an invite code WHEN mapping it to a DTO THEN sends no code`() {
        // Given
        val entity = memberEntity(
            id = "m-1",
            inviteCode = "Xy7kQ2",
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertNull(dto.inviteCode)
    }

    @Test
    fun `GIVEN a person with a code added to a group WHEN mapping them THEN the new row has no code`() {
        // Given
        val member = GroupMember(
            id = "m-4",
            name = "Carla",
            avatarColor = AvatarColor.SAND,
            isMe = false,
            hasJoined = false,
            userId = null,
            inviteCode = "Xy7kQ2",
            photoUrl = null,
        )

        // When
        val entity = mapper.toMemberEntity(
            groupId = "group-1",
            member = member,
            addedAt = 5_000L,
        )

        // Then
        assertNull(entity.inviteCode)
    }

    @Test
    fun `GIVEN a new group whose members carry codes WHEN mapping its members THEN none of them has a code`() {
        // Given
        val group = newGroup.copy(members = newGroup.members.map { it.copy(inviteCode = "Xy7kQ2") })

        // When
        val entities = mapper.toMemberEntities(
            group = group,
            createdAt = 1_000L,
            ownerUserId = "user-1",
        )

        // Then
        assertEquals(listOf(null, null, null), entities.map { it.inviteCode })
    }

    @Test
    fun `GIVEN a group this device account created WHEN mapping to the domain THEN is created by me`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                createdBy = "user-1",
                ownerUserId = "user-1",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertTrue(mapped.isCreatedByMe)
    }

    @Test
    fun `GIVEN a group made here before any account WHEN mapping to the domain THEN is created by me`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                createdBy = null,
                ownerUserId = null,
                pendingSync = true,
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertTrue(mapped.isCreatedByMe)
    }

    @Test
    fun `GIVEN a group someone else created WHEN mapping to the domain THEN is not created by me`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                createdBy = "user-2",
                ownerUserId = "user-1",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertFalse(mapped.isCreatedByMe)
    }

    @Test
    fun `GIVEN a group whose creator deleted their account WHEN mapping to the domain THEN is not created by me`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                createdBy = null,
                ownerUserId = "user-1",
            ),
        )

        // When
        val mapped = mapper
            .toDomain(
                groups = groups,
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertFalse(mapped.isCreatedByMe)
    }

    @Test
    fun `GIVEN another member someone joined as WHEN mapping it to a DTO THEN sends no account and keeps the rest`() {
        // Given
        val entity = memberEntity(
            id = "m-2",
            name = "Carla",
            avatarColor = "sand",
            userId = "user-2",
            isMe = false,
            addedAt = 4L,
            inviteCode = "c3Rt9z",
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertEquals(
            GroupMemberDto(
                id = "m-2",
                groupId = "group-1",
                userId = null,
                name = "Carla",
                avatarColor = "sand",
                addedAt = 4L,
                updatedAt = 1L,
                inviteCode = null,
            ),
            dto,
        )
    }

    @Test
    fun `GIVEN an account added to the group and not synced yet WHEN mapping it to a DTO THEN sends its account`() {
        // Given
        val entity = memberEntity(
            id = "m-3",
            name = "Bruno",
            userId = "user-3",
            isMe = false,
            pendingSync = true,
            inviteCode = null,
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertEquals("user-3", dto.userId)
    }

    @Test
    fun `GIVEN a member that is just a name WHEN mapping it to a DTO THEN sends no account`() {
        // Given
        val entity = memberEntity(
            id = "m-2",
            userId = null,
            isMe = false,
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertNull(dto.userId)
    }

    @Test
    fun `GIVEN this device user before any account WHEN mapping it to a DTO THEN sends no account`() {
        // Given
        val entity = memberEntity(
            id = "m-1",
            userId = null,
            isMe = true,
        )

        // When
        val dto = mapper.toDto(entity)

        // Then
        assertNull(dto.userId)
    }

    private val newGroup = Group(
        id = "group-1",
        name = "Viagem Floripa",
        type = GroupType.TRIP,
        color = AvatarColor.PEACH,
        shape = GroupShape.SQUARE,
        photo = null,
        currency = GroupCurrency.BRL,
        members = listOf(
            GroupMember(
                id = "m-1",
                name = "Pierre",
                avatarColor = AvatarColor.LILAC,
                isMe = true,
                hasJoined = true,
                userId = null,
                inviteCode = null,
                photoUrl = null,
            ),
            GroupMember(
                id = "m-2",
                name = "Ana",
                avatarColor = AvatarColor.GREEN,
                isMe = false,
                hasJoined = false,
                userId = null,
                inviteCode = null,
                photoUrl = null,
            ),
            GroupMember(
                id = "m-3",
                name = "Bruno",
                avatarColor = AvatarColor.SAND,
                isMe = false,
                hasJoined = false,
                userId = null,
                inviteCode = null,
                photoUrl = null,
            ),
        ),
        isPending = true,
        inviteCode = null,
        isCreatedByMe = true,
        defaultSplit = null,
        updatedAt = 0L,
        simplifiesDebts = false,
        isSimplifyDebtsPending = false,
        simplifyDebtsChangedBy = null,
        simplifyDebtsConflictBy = null,
        reminder = GroupReminder.Default,
        reminderDismissedAt = 0L,
        reminderCountsFrom = 0L,
    )

    @Test
    fun `GIVEN exceptions by category WHEN they go to Room and back THEN the group has them unknown modes left out`() {
        // Given
        val market =
            CategorySplit(
                categoryId = "food.market",
                mode = DefaultSplitMode.EQUAL,
                weights = mapOf("m-1" to 1L, "m-2" to 1L),
            )
        val split =
            GroupDefaultSplit(
                mode = DefaultSplitMode.SHARES,
                weights = mapOf("m-1" to 3L, "m-2" to 1L),
                exceptions = listOf(market),
            )
        val encoded = mapper.encode(split, over = null).replace(
            "]}]}",
            "]},{\"category_id\":\"home\",\"mode\":\"income\",\"weights\":[]}]}",
        )
        val stored = groupEntity(id = "group-1").copy(defaultSplit = encoded)

        // When
        val group = mapper
            .toDomain(
                groups = listOf(stored),
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(split, group.defaultSplit)
    }

    @Test
    fun `GIVEN a default split WHEN it goes to Room and back THEN the group has it as saved`() {
        // Given
        val split =
            GroupDefaultSplit(
                mode = DefaultSplitMode.SHARES,
                weights = mapOf("m-1" to 3L, "m-2" to 1L),
                exceptions = emptyList(),
            )
        val stored = groupEntity(id = "group-1").copy(defaultSplit = mapper.encode(split, over = null))

        // When
        val group = mapper
            .toDomain(
                groups = listOf(stored),
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(split, group.defaultSplit)
    }

    @Test
    fun `GIVEN a default split in a mode this version does not know WHEN mapping THEN the group splits equally`() {
        // Given
        val stored = groupEntity(id = "group-1").copy(defaultSplit = """{"mode":"items","weights":[]}""")

        // When
        val group = mapper
            .toDomain(
                groups = listOf(stored),
                members = emptyList(),
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertNull(group.defaultSplit)
    }

    @Test
    fun `GIVEN a server row with a default split WHEN it goes up again THEN the same split is sent`() {
        // Given
        val dto = Json
            .parseToJsonElement(
                """{"mode":"percent","weights":[{"member_id":"m-1","weight":75}],"exceptions":[{"category":"food"}]}""",
            ).jsonObject
        val entity = mapper.toEntity(serverGroup(dto), ownerUserId = "user-1")

        // When
        val pushed = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(dto, pushed.defaultSplit)
        assertNull(entity.splitIncomes)
    }

    @Test
    fun `GIVEN a stored split with a key this version lacks WHEN encoding one over it THEN it keeps it`() {
        // Given
        val stored = """{"mode":"shares","weights":[{"member_id":"m-1","weight":2}],"rounding":[1]}"""
        val split =
            GroupDefaultSplit(
                mode = DefaultSplitMode.EQUAL,
                weights = mapOf("m-1" to 0L),
                exceptions = emptyList(),
            )

        // When
        val text = mapper.encode(split, over = stored)

        // Then
        assertEquals(
            """{"mode":"equal","weights":[{"member_id":"m-1","weight":0}],"rounding":[1],"exceptions":[]}""",
            text,
        )
        val back = groupEntity(id = "group-1").copy(defaultSplit = text)
        assertEquals(
            split,
            mapper
                .toDomain(
                    groups = listOf(back),
                    members = emptyList(),
                    photos = emptyList(),
                    myPhotoUrl = null,
                ).single()
                .defaultSplit,
        )
    }

    @Test
    fun `GIVEN a member who joined with a photo WHEN mapping to the domain THEN the member shows that photo`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-2",
                userId = "user-2",
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-2",
                photoUrl = "https://photos/ana.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = photos,
            myPhotoUrl = null,
        )

        // Then
        assertEquals(
            "https://photos/ana.jpg",
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN a member that is just a name WHEN mapping to the domain THEN the member has no photo`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-3",
                userId = null,
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-2",
                photoUrl = "https://photos/ana.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = photos,
            myPhotoUrl = null,
        )

        // Then
        assertNull(
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN a member who joined with no photo stored WHEN mapping to the domain THEN the member has no photo`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-2",
                userId = "user-2",
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-3",
                photoUrl = "https://photos/bruno.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = photos,
            myPhotoUrl = null,
        )

        // Then
        assertNull(
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN this device user with a stored photo WHEN mapping to the domain THEN shows the profile photo instead`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-1",
                userId = "user-1",
                isMe = true,
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-1",
                photoUrl = "https://photos/pierre-synced.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = photos,
            myPhotoUrl = "https://photos/pierre-local.jpg",
        )

        // Then
        assertEquals(
            "https://photos/pierre-local.jpg",
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN this device user removed the profile photo WHEN mapping to the domain THEN shows no photo`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-1",
                userId = "user-1",
                isMe = true,
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-1",
                photoUrl = "https://photos/pierre-synced.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = photos,
            myPhotoUrl = null,
        )

        // Then
        assertNull(
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN this device user before any account WHEN mapping to the domain THEN shows the profile photo`() {
        // Given
        val members = listOf(
            memberEntity(
                id = "m-1",
                userId = null,
                isMe = true,
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = listOf(groupEntity(id = "group-1")),
            members = members,
            photos = emptyList(),
            myPhotoUrl = "https://photos/pierre-local.jpg",
        )

        // Then
        assertEquals(
            "https://photos/pierre-local.jpg",
            mapped
                .single()
                .members
                .single()
                .photoUrl,
        )
    }

    @Test
    fun `GIVEN the same account in two groups WHEN mapping to the domain THEN both show the same photo`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"), groupEntity(id = "group-2"))
        val members = listOf(
            memberEntity(
                id = "m-2",
                groupId = "group-1",
                userId = "user-2",
            ),
            memberEntity(
                id = "m-5",
                groupId = "group-2",
                userId = "user-2",
            ),
        )
        val photos = listOf(
            photo(
                userId = "user-2",
                photoUrl = "https://photos/ana.jpg",
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = groups,
            members = members,
            photos = photos,
            myPhotoUrl = null,
        )

        // Then
        assertEquals(
            listOf("https://photos/ana.jpg", "https://photos/ana.jpg"),
            mapped.map { it.members.single().photoUrl },
        )
    }

    @Test
    fun `GIVEN a profile with neither a photo nor a link code WHEN mapping it to an entity THEN there is no row`() {
        // Given
        val dto = MemberPhotoDto(
            userId = "user-2",
            photoUrl = null,
            shareCode = null,
        )

        // When
        val entity = mapper.toEntity(dto)

        // Then
        assertNull(entity)
    }

    @Test
    fun `GIVEN a profile with a link code and no photo WHEN mapping it to an entity THEN the row keeps the code`() {
        // Given
        val dto = MemberPhotoDto(
            userId = "user-2",
            photoUrl = null,
            shareCode = "AnaCode123",
        )

        // When
        val entity = mapper.toEntity(dto)

        // Then
        assertEquals(
            MemberPhotoEntity(
                userId = "user-2",
                photoUrl = null,
                shareCode = "AnaCode123",
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN a profile with a photo WHEN mapping it to an entity THEN the row has its account and photo`() {
        // Given
        val dto = MemberPhotoDto(
            userId = "user-2",
            photoUrl = "https://photos/ana.jpg",
            shareCode = null,
        )

        // When
        val entity = mapper.toEntity(dto)

        // Then
        assertEquals(
            photo(
                userId = "user-2",
                photoUrl = "https://photos/ana.jpg",
            ),
            entity,
        )
    }

    @Test
    fun `GIVEN a known shape code WHEN mapping to the domain THEN reads that shape`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                shape = "petal",
            ),
        )

        // When
        val mapped = toDomain(groups)

        // Then
        assertEquals(GroupShape.PETAL, mapped.shape)
    }

    @Test
    fun `GIVEN a shape this version does not know WHEN mapping to the domain THEN reads it as a square`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                shape = "star",
            ),
        )

        // When
        val mapped = toDomain(groups)

        // Then
        assertEquals(GroupShape.SQUARE, mapped.shape)
    }

    @Test
    fun `GIVEN a group made before shapes WHEN mapping to the domain THEN reads it as a square`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                shape = null,
            ),
        )

        // When
        val mapped = toDomain(groups)

        // Then
        assertEquals(GroupShape.SQUARE, mapped.shape)
    }

    @Test
    fun `GIVEN a photo not up yet and an older server photo WHEN mapping to the domain THEN shows the pending one`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                photoUrl = groupPhotoUrl,
                pendingPhoto = photoJpeg,
            ),
        )

        // When
        val mapped = toDomain(groups)

        // Then
        assertEquals(ProfilePhoto.Pending(photoJpeg), mapped.photo)
    }

    @Test
    fun `GIVEN only a server photo WHEN mapping to the domain THEN shows that photo`() {
        // Given
        val groups = listOf(
            groupEntity(
                id = "group-1",
                photoUrl = groupPhotoUrl,
            ),
        )

        // When
        val mapped = toDomain(groups)

        // Then
        assertEquals(ProfilePhoto.Remote(groupPhotoUrl), mapped.photo)
    }

    @Test
    fun `GIVEN a group without a photo WHEN mapping to the domain THEN has no photo`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))

        // When
        val mapped = toDomain(groups)

        // Then
        assertNull(mapped.photo)
    }

    @Test
    fun `GIVEN a new group with a shape WHEN mapping it to an entity THEN stores its code and no photo`() {
        // Given
        val group = newGroup.copy(shape = GroupShape.COOKIE)

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertEquals("cookie", entity.shape)
        assertNull(entity.photoUrl)
        assertNull(entity.pendingPhoto)
    }

    @Test
    fun `GIVEN a group with a photo not up yet WHEN mapping it to an entity THEN keeps the bytes without a URL`() {
        // Given
        val group = newGroup.copy(photo = ProfilePhoto.Pending(photoJpeg))

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertTrue(photoJpeg.contentEquals(entity.pendingPhoto))
        assertNull(entity.photoUrl)
    }

    @Test
    fun `GIVEN a group with a server photo WHEN mapping it to an entity THEN keeps the URL without bytes`() {
        // Given
        val group = newGroup.copy(photo = ProfilePhoto.Remote(groupPhotoUrl))

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertEquals(groupPhotoUrl, entity.photoUrl)
        assertNull(entity.pendingPhoto)
    }

    @Test
    fun `GIVEN a stored group with a shape WHEN mapping it to a DTO THEN sends the shape code as stored`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            shape = "star",
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals("star", dto.shape)
    }

    @Test
    fun `GIVEN the URL a photo will have WHEN mapping the group to a DTO THEN sends that URL over the stored one`() {
        // Given
        val entity = groupEntity(
            id = "group-1",
            photoUrl = groupPhotoUrl,
            pendingPhoto = photoJpeg,
        )
        val nextUrl = "https://cdn.test/group-photos/group-1/photo.jpg?v=9"

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = nextUrl,
        )

        // Then
        assertEquals(nextUrl, dto.photoUrl)
    }

    @Test
    fun `GIVEN a server group with a shape and photo WHEN mapping it to an entity THEN keeps both and no bytes`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-1",
        ).copy(
            shape = "circle",
            photoUrl = groupPhotoUrl,
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals("circle", entity.shape)
        assertEquals(groupPhotoUrl, entity.photoUrl)
        assertNull(entity.pendingPhoto)
    }

    @Test
    fun `GIVEN a group from the server without a shape WHEN mapping it to an entity THEN stores no shape`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-1",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertNull(entity.shape)
        assertNull(entity.photoUrl)
    }

    @Test
    fun `GIVEN the switch turned on here and lost to someone WHEN mapping to the domain THEN carries it all`() {
        // Given
        val stored = groupEntity(id = "group-1").copy(
            simplifyDebts = true,
            simplifyDebtsAt = 9L,
            simplifyDebtsBy = "user-1",
            simplifyDebtsChange = simplificationJson,
            simplifyDebtsPending = true,
            simplifyDebtsConflictBy = "user-2",
        )

        // When
        val group = toDomain(listOf(stored))

        // Then
        assertTrue(group.simplifiesDebts)
        assertTrue(group.isSimplifyDebtsPending)
        assertEquals("user-1", group.simplifyDebtsChangedBy)
        assertEquals("user-2", group.simplifyDebtsConflictBy)
    }

    @Test
    fun `GIVEN a group nobody ever simplified WHEN mapping to the domain THEN the switch is off and synced`() {
        // Given
        val stored = groupEntity(id = "group-1")

        // When
        val group = toDomain(listOf(stored))

        // Then
        assertFalse(group.simplifiesDebts)
        assertFalse(group.isSimplifyDebtsPending)
        assertNull(group.simplifyDebtsChangedBy)
        assertNull(group.simplifyDebtsConflictBy)
    }

    @Test
    fun `GIVEN a server row with the switch on WHEN mapping it to an entity THEN keeps its stamp and author synced`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        ).copy(
            simplifyDebts = true,
            simplifyDebtsAt = 42L,
            simplifyDebtsBy = "user-2",
            simplifyDebtsChange = Json.parseToJsonElement(simplificationJson).jsonObject,
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertTrue(entity.simplifyDebts)
        assertEquals(42L, entity.simplifyDebtsAt)
        assertEquals("user-2", entity.simplifyDebtsBy)
        assertNull(entity.simplifyDebtsChange)
        assertFalse(entity.simplifyDebtsPending)
        assertNull(entity.simplifyDebtsConflictBy)
    }

    @Test
    fun `GIVEN a server without the switch WHEN mapping its row to an entity THEN reads it off and synced`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertFalse(entity.simplifyDebts)
        assertEquals(0L, entity.simplifyDebtsAt)
        assertNull(entity.simplifyDebtsBy)
        assertFalse(entity.simplifyDebtsPending)
        assertNull(entity.simplifyDebtsConflictBy)
    }

    @Test
    fun `GIVEN the switch changed here WHEN mapping the group to a DTO THEN sends the change and no author`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(
            simplifyDebts = true,
            simplifyDebtsAt = 9L,
            simplifyDebtsBy = "user-1",
            simplifyDebtsChange = simplificationJson,
            simplifyDebtsPending = true,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(true, dto.simplifyDebts)
        assertEquals(9L, dto.simplifyDebtsAt)
        assertNull(dto.simplifyDebtsBy)
        assertEquals(Json.parseToJsonElement(simplificationJson).jsonObject, dto.simplifyDebtsChange)
    }

    @Test
    fun `GIVEN the switch the server already has WHEN mapping the group to a DTO THEN sends no change and no author`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(
            simplifyDebts = true,
            simplifyDebtsAt = 4L,
            simplifyDebtsBy = "user-2",
            simplifyDebtsChange = simplificationJson,
            simplifyDebtsPending = false,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(true, dto.simplifyDebts)
        assertEquals(4L, dto.simplifyDebtsAt)
        assertNull(dto.simplifyDebtsBy)
        assertNull(dto.simplifyDebtsChange)
    }

    @Test
    fun `GIVEN the pairs before and after simplifying WHEN encoding the change THEN writes the server JSON`() {
        // Given
        val change = SimplifyDebtsChange(
            before = listOf(
                SimplifyDebtsPair(
                    fromMemberId = "m-2",
                    toMemberId = "m-1",
                    amountMinor = 3_000L,
                    currency = null,
                ),
                SimplifyDebtsPair(
                    fromMemberId = "m-3",
                    toMemberId = "m-2",
                    amountMinor = 3_000L,
                    currency = null,
                ),
            ),
            after = listOf(
                SimplifyDebtsPair(
                    fromMemberId = "m-3",
                    toMemberId = "m-1",
                    amountMinor = 3_000L,
                    currency = null,
                ),
            ),
        )

        // When
        val encoded = mapper.encode(change)

        // Then
        assertEquals(Json.parseToJsonElement(simplificationJson), Json.parseToJsonElement(encoded))
    }

    @Test
    fun `GIVEN pairs in their own currency WHEN encoding the change THEN each pair writes its currency`() {
        // Given
        val change = SimplifyDebtsChange(
            before = listOf(
                SimplifyDebtsPair(
                    fromMemberId = "m-2",
                    toMemberId = "m-1",
                    amountMinor = 3_000L,
                    currency = "USD",
                ),
                SimplifyDebtsPair(
                    fromMemberId = "m-2",
                    toMemberId = "m-1",
                    amountMinor = 500L,
                    currency = null,
                ),
            ),
            after = emptyList(),
        )

        // When
        val encoded = mapper.encode(change)

        // Then
        assertEquals(
            Json.parseToJsonElement(
                """{"before":[{"from":"m-2","to":"m-1","amount":3000,"currency":"USD"},""" +
                    """{"from":"m-2","to":"m-1","amount":500}],"after":[]}""",
            ),
            Json.parseToJsonElement(encoded),
        )
    }

    @Test
    fun `GIVEN a change with no pairs WHEN encoding it THEN writes both lists empty`() {
        // Given
        val change = SimplifyDebtsChange(
            before = emptyList(),
            after = emptyList(),
        )

        // When
        val encoded = mapper.encode(change)

        // Then
        assertEquals(Json.parseToJsonElement("""{"before":[],"after":[]}"""), Json.parseToJsonElement(encoded))
    }

    @Test
    fun `GIVEN a stored reminder and a dismissed banner WHEN mapping to the domain THEN carries both`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(
            reminderEnabled = false,
            reminderKind = "monthly",
            reminderDay = 31,
            reminderMinute = 725,
            reminderDismissedAt = 4_000L,
        )

        // When
        val group = toDomain(listOf(entity))

        // Then
        assertEquals(
            GroupReminder(
                isEnabled = false,
                kind = ReminderKind.MONTHLY,
                day = 31,
                minute = 725,
            ),
            group.reminder,
        )
        assertEquals(4_000L, group.reminderDismissedAt)
    }

    @Test
    fun `GIVEN a group stored before reminders WHEN mapping to the domain THEN reads Monday 10 00 and no dismissal`() {
        // Given
        val entity = groupEntity(id = "group-1")

        // When
        val group = toDomain(listOf(entity))

        // Then
        assertEquals(GroupReminder.Default, group.reminder)
        assertEquals(0L, group.reminderDismissedAt)
    }

    @Test
    fun `GIVEN a stored reminder out of range WHEN mapping to the domain THEN clamps it instead of throwing`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(
            reminderKind = "yearly",
            reminderDay = 99,
            reminderMinute = 5_000,
        )

        // When
        val group = toDomain(listOf(entity))

        // Then
        assertEquals(
            GroupReminder(
                isEnabled = true,
                kind = ReminderKind.WEEKLY,
                day = 7,
                minute = 1_439,
            ),
            group.reminder,
        )
    }

    @Test
    fun `GIVEN a new group with a monthly reminder WHEN mapping it to an entity THEN stores its four fields`() {
        // Given
        val group = newGroup.copy(
            reminder = GroupReminder(
                isEnabled = false,
                kind = ReminderKind.MONTHLY,
                day = 15,
                minute = 90,
            ),
        )

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertFalse(entity.reminderEnabled)
        assertEquals("monthly", entity.reminderKind)
        assertEquals(15, entity.reminderDay)
        assertEquals(90, entity.reminderMinute)
    }

    @Test
    fun `GIVEN a new group with the default reminder WHEN mapping it to an entity THEN stores Monday 10 00 on`() {
        // Given
        val group = newGroup

        // When
        val entity = mapper.toEntity(
            group = group,
            createdAt = 1_000L,
            ownerUserId = null,
        )

        // Then
        assertTrue(entity.reminderEnabled)
        assertEquals("weekly", entity.reminderKind)
        assertEquals(1, entity.reminderDay)
        assertEquals(600, entity.reminderMinute)
    }

    @Test
    fun `GIVEN a server row with a reminder WHEN mapping it to an entity THEN keeps its four fields`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        ).copy(
            reminderEnabled = false,
            reminderKind = "monthly",
            reminderDay = 30,
            reminderMinute = 1_080,
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertFalse(entity.reminderEnabled)
        assertEquals("monthly", entity.reminderKind)
        assertEquals(30, entity.reminderDay)
        assertEquals(1_080, entity.reminderMinute)
    }

    @Test
    fun `GIVEN a server row without the reminder columns WHEN mapping it to an entity THEN reads Monday 10 00 on`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertTrue(entity.reminderEnabled)
        assertEquals("weekly", entity.reminderKind)
        assertEquals(1, entity.reminderDay)
        assertEquals(600, entity.reminderMinute)
    }

    @Test
    fun `GIVEN a server row out of range WHEN mapping it to an entity THEN clamps it without throwing`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        ).copy(
            reminderKind = "daily",
            reminderDay = 50,
            reminderMinute = -10,
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals("weekly", entity.reminderKind)
        assertEquals(7, entity.reminderDay)
        assertEquals(0, entity.reminderMinute)
    }

    @Test
    fun `GIVEN a stored reminder WHEN mapping the group to a DTO THEN sends its four fields`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(
            reminderEnabled = false,
            reminderKind = "monthly",
            reminderDay = 12,
            reminderMinute = 840,
        )

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(false, dto.reminderEnabled)
        assertEquals("monthly", dto.reminderKind)
        assertEquals(12, dto.reminderDay)
        assertEquals(840, dto.reminderMinute)
    }

    @Test
    fun `GIVEN I was added before the reminder changed WHEN mapping to the domain THEN counts from the change`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1").copy(reminderUpdatedAt = 5_000L))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = true,
                addedAt = 2_000L,
            ),
        )

        // When
        val group = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(5_000L, group.reminderCountsFrom)
    }

    @Test
    fun `GIVEN I was added after the reminder changed WHEN mapping to the domain THEN counts from my joining`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1").copy(reminderUpdatedAt = 5_000L))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = false,
                addedAt = 1_000L,
            ),
            memberEntity(
                id = "m-2",
                isMe = true,
                addedAt = 9_000L,
            ),
            memberEntity(
                id = "m-3",
                isMe = false,
                addedAt = 12_000L,
            ),
        )

        // When
        val group = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(9_000L, group.reminderCountsFrom)
    }

    @Test
    fun `GIVEN a group without my member WHEN mapping to the domain THEN counts from the reminder change alone`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1").copy(reminderUpdatedAt = 5_000L))
        val members = listOf(
            memberEntity(
                id = "m-1",
                isMe = false,
                addedAt = 9_000L,
            ),
        )

        // When
        val group = mapper
            .toDomain(
                groups = groups,
                members = members,
                photos = emptyList(),
                myPhotoUrl = null,
            ).single()

        // Then
        assertEquals(5_000L, group.reminderCountsFrom)
    }

    @Test
    fun `GIVEN a reminder never stamped and no member of mine WHEN mapping to the domain THEN counts every one`() {
        // Given
        val groups = listOf(groupEntity(id = "group-1"))

        // When
        val group = toDomain(groups)

        // Then
        assertEquals(0L, group.reminderCountsFrom)
    }

    @Test
    fun `GIVEN I joined two groups at different times WHEN mapping to the domain THEN each counts from mine`() {
        // Given
        val groups = listOf(
            groupEntity(id = "group-1").copy(reminderUpdatedAt = 1_000L),
            groupEntity(id = "group-2").copy(reminderUpdatedAt = 1_000L),
        )
        val members = listOf(
            memberEntity(
                id = "m-1",
                groupId = "group-1",
                isMe = true,
                addedAt = 3_000L,
            ),
            memberEntity(
                id = "m-2",
                groupId = "group-2",
                isMe = true,
                addedAt = 8_000L,
            ),
        )

        // When
        val mapped = mapper.toDomain(
            groups = groups,
            members = members,
            photos = emptyList(),
            myPhotoUrl = null,
        )

        // Then
        assertEquals(listOf(3_000L, 8_000L), mapped.map { it.reminderCountsFrom })
    }

    @Test
    fun `GIVEN a new group WHEN mapping it to an entity THEN its reminder is stamped at the creation time`() {
        // Given
        val createdAt = 42_000L

        // When
        val entity = mapper.toEntity(
            group = newGroup,
            createdAt = createdAt,
            ownerUserId = "user-1",
        )

        // Then
        assertEquals(42_000L, entity.reminderUpdatedAt)
    }

    @Test
    fun `GIVEN a stored reminder change WHEN mapping the group to a DTO THEN sends its stamp`() {
        // Given
        val entity = groupEntity(id = "group-1").copy(reminderUpdatedAt = 6_000L)

        // When
        val dto = mapper.toDto(
            entity = entity,
            userId = "user-1",
            photoUrl = null,
        )

        // Then
        assertEquals(6_000L, dto.reminderUpdatedAt)
    }

    @Test
    fun `GIVEN a server row with the reminder stamp WHEN mapping it to an entity THEN keeps that stamp`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        ).copy(reminderUpdatedAt = 8_000L)

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals(8_000L, entity.reminderUpdatedAt)
    }

    @Test
    fun `GIVEN a server row without the reminder stamp WHEN mapping it to an entity THEN reads it as never changed`() {
        // Given
        val dto = groupDto(
            id = "group-1",
            createdBy = "user-2",
        )

        // When
        val entity = mapper.toEntity(dto, ownerUserId = "user-1")

        // Then
        assertEquals(0L, entity.reminderUpdatedAt)
    }

    private val simplificationJson =
        """{"before":[{"from":"m-2","to":"m-1","amount":3000},{"from":"m-3","to":"m-2","amount":3000}],""" +
            """"after":[{"from":"m-3","to":"m-1","amount":3000}]}"""
    private val photoJpeg = byteArrayOf(1, 2, 3)
    private val groupPhotoUrl = "https://cdn.test/group-photos/group-1/photo.jpg?v=1"

    private fun toDomain(groups: List<GroupEntity>): Group = mapper
        .toDomain(
            groups = groups,
            members = emptyList(),
            photos = emptyList(),
            myPhotoUrl = null,
        ).single()

    private fun serverGroup(defaultSplit: JsonObject): GroupDto = GroupDto(
        id = "group-1",
        createdBy = "user-1",
        name = "Apê 302",
        type = "home",
        color = "blue",
        currency = "BRL",
        addedAt = 1L,
        updatedAt = 2L,
        inviteCode = null,
        defaultSplit = defaultSplit,
        shape = null,
        photoUrl = null,
        simplifyDebts = null,
        simplifyDebtsAt = null,
        simplifyDebtsBy = null,
        simplifyDebtsChange = null,
        reminderEnabled = null,
        reminderKind = null,
        reminderDay = null,
        reminderMinute = null,
        reminderUpdatedAt = null,
    )

    private fun photo(
        userId: String,
        photoUrl: String,
    ): MemberPhotoEntity = MemberPhotoEntity(
        userId = userId,
        photoUrl = photoUrl,
        shareCode = null,
    )

    private fun groupEntity(
        id: String,
        type: String = "trip",
        color: String = "blue",
        currency: String = "BRL",
        createdBy: String? = "user-1",
        addedAt: Long = 1L,
        updatedAt: Long = 1L,
        pendingSync: Boolean = false,
        ownerUserId: String? = "user-1",
        inviteCode: String? = null,
        isOnServer: Boolean = inviteCode != null || !pendingSync,
        shape: String? = null,
        photoUrl: String? = null,
        pendingPhoto: ByteArray? = null,
    ): GroupEntity = GroupEntity(
        id = id,
        name = "Viagem Floripa",
        type = type,
        color = color,
        currency = currency,
        createdBy = createdBy,
        addedAt = addedAt,
        updatedAt = updatedAt,
        pendingSync = pendingSync,
        ownerUserId = ownerUserId,
        inviteCode = inviteCode,
        defaultSplit = null,
        splitIncomes = null,
        shape = shape,
        photoUrl = photoUrl,
        pendingPhoto = pendingPhoto,
        simplifyDebts = false,
        simplifyDebtsAt = 0L,
        simplifyDebtsBy = null,
        simplifyDebtsChange = null,
        simplifyDebtsPending = false,
        simplifyDebtsConflictBy = null,
        isOnServer = isOnServer,
        reminderEnabled = true,
        reminderKind = "weekly",
        reminderDay = 1,
        reminderMinute = 600,
        reminderDismissedAt = 0L,
        reminderUpdatedAt = 0L,
    )

    private fun memberEntity(
        id: String,
        groupId: String = "group-1",
        name: String = "Ana",
        avatarColor: String = "green",
        userId: String? = null,
        isMe: Boolean = false,
        addedAt: Long = 1L,
        pendingSync: Boolean = false,
        isRemoved: Boolean = false,
        inviteCode: String? = null,
    ): GroupMemberEntity = GroupMemberEntity(
        id = id,
        groupId = groupId,
        name = name,
        avatarColor = avatarColor,
        userId = userId,
        isMe = isMe,
        addedAt = addedAt,
        updatedAt = 1L,
        pendingSync = pendingSync,
        isRemoved = isRemoved,
        inviteCode = inviteCode,
    )

    private fun groupDto(
        id: String,
        createdBy: String?,
        inviteCode: String? = null,
    ): GroupDto = GroupDto(
        id = id,
        createdBy = createdBy,
        name = "Viagem Floripa",
        type = "trip",
        color = "blue",
        currency = "BRL",
        addedAt = 1L,
        updatedAt = 7L,
        inviteCode = inviteCode,
        defaultSplit = null,
        shape = null,
        photoUrl = null,
        simplifyDebts = null,
        simplifyDebtsAt = null,
        simplifyDebtsBy = null,
        simplifyDebtsChange = null,
        reminderEnabled = null,
        reminderKind = null,
        reminderDay = null,
        reminderMinute = null,
        reminderUpdatedAt = null,
    )

    private fun memberDto(
        id: String,
        userId: String?,
        inviteCode: String? = null,
    ): GroupMemberDto = GroupMemberDto(
        id = id,
        groupId = "group-1",
        userId = userId,
        name = "Ana",
        avatarColor = "green",
        addedAt = 2L,
        updatedAt = 8L,
        inviteCode = inviteCode,
    )
}
