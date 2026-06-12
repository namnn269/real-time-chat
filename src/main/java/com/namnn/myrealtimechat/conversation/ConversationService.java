package com.namnn.myrealtimechat.conversation;

import tools.jackson.databind.ObjectMapper;
import com.namnn.myrealtimechat.common.ApiException;
import com.namnn.myrealtimechat.message.MessageEntity;
import com.namnn.myrealtimechat.message.MessageRepository;
import com.namnn.myrealtimechat.message.MessageView;
import com.namnn.myrealtimechat.outbox.OutboxService;
import com.namnn.myrealtimechat.realtime.RealtimeEvent;
import com.namnn.myrealtimechat.realtime.RedisChatEvent;
import com.namnn.myrealtimechat.user.UserEntity;
import com.namnn.myrealtimechat.user.UserRepository;
import com.namnn.myrealtimechat.user.UserView;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConversationService {
    private final ConversationRepository conversationRepository;
    private final ConversationParticipantRepository participantRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;

    @Transactional
    public ConversationView createDirect(Long currentUserId, DirectConversationRequest request) {
        UserEntity other = userRepository.findByUsername(normalize(request.username()))
                .orElseThrow(() -> ApiException.notFound("User not found"));
        if (other.getId().equals(currentUserId)) {
            throw ApiException.badRequest("INVALID_PARTICIPANT", "Cannot create a direct conversation with yourself");
        }
        userRepository.lockUsers(List.of(currentUserId, other.getId()));
        String directKey = directKey(currentUserId, other.getId());
        Optional<ConversationEntity> existing = conversationRepository.findByDirectKey(directKey);
        if (existing.isPresent()) {
            return get(currentUserId, existing.get().getId());
        }

        LocalDateTime now = LocalDateTime.now();
        ConversationEntity conversation = conversationRepository.save(ConversationEntity.builder()
                .type(ConversationEntity.ConversationType.DIRECT)
                .createdBy(currentUserId)
                .directKey(directKey)
                .createdAt(now)
                .updatedAt(now)
                .build());
        participantRepository.saveAll(List.of(
                participant(conversation.getId(), currentUserId,
                        ConversationParticipantEntity.ParticipantRole.MEMBER, now),
                participant(conversation.getId(), other.getId(),
                        ConversationParticipantEntity.ParticipantRole.MEMBER, now)
        ));
        enqueueConversationUpdated(conversation.getId(), Set.of(currentUserId, other.getId()));
        return get(currentUserId, conversation.getId());
    }

    @Transactional
    public ConversationView createGroup(Long currentUserId, GroupConversationRequest request) {
        Set<String> usernames = request.usernames().stream()
                .map(this::normalize)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<UserEntity> users = userRepository.findByUsernameIn(usernames);
        if (users.size() != usernames.size()) {
            throw ApiException.badRequest("UNKNOWN_PARTICIPANT", "One or more usernames do not exist");
        }

        LocalDateTime now = LocalDateTime.now();
        ConversationEntity conversation = conversationRepository.save(ConversationEntity.builder()
                .type(ConversationEntity.ConversationType.GROUP)
                .title(request.title().trim())
                .createdBy(currentUserId)
                .createdAt(now)
                .updatedAt(now)
                .build());
        List<ConversationParticipantEntity> participants = new ArrayList<>();
        participants.add(participant(conversation.getId(), currentUserId,
                ConversationParticipantEntity.ParticipantRole.OWNER, now));
        users.stream().filter(user -> !user.getId().equals(currentUserId)).forEach(user ->
                participants.add(participant(conversation.getId(), user.getId(),
                        ConversationParticipantEntity.ParticipantRole.MEMBER, now)));
        participantRepository.saveAll(participants);
        enqueueConversationUpdated(conversation.getId(), activeUserIds(conversation.getId()));
        return get(currentUserId, conversation.getId());
    }

    @Transactional(readOnly = true)
    public List<ConversationView> list(Long currentUserId) {
        List<ConversationParticipantEntity> memberships = participantRepository.findActiveByUserId(currentUserId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        Map<Long, ConversationParticipantEntity> membershipByConversation = memberships.stream()
                .collect(Collectors.toMap(ConversationParticipantEntity::getConversationId, Function.identity()));
        return conversationRepository.findAllById(membershipByConversation.keySet()).stream()
                .sorted(Comparator.comparing(ConversationEntity::getUpdatedAt).reversed())
                .map(conversation -> toView(conversation, membershipByConversation.get(conversation.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConversationView get(Long currentUserId, Long conversationId) {
        ConversationParticipantEntity membership = requireMember(conversationId, currentUserId);
        ConversationEntity conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> ApiException.notFound("Conversation not found"));
        return toView(conversation, membership);
    }

    @Transactional
    public ConversationView addParticipants(Long currentUserId, Long conversationId, UsernamesRequest request) {
        ConversationEntity conversation = requireGroup(conversationId);
        requireManager(conversationId, currentUserId);
        Set<String> usernames = request.usernames().stream().map(this::normalize).collect(Collectors.toSet());
        List<UserEntity> users = userRepository.findByUsernameIn(usernames);
        if (users.size() != usernames.size()) {
            throw ApiException.badRequest("UNKNOWN_PARTICIPANT", "One or more usernames do not exist");
        }
        LocalDateTime now = LocalDateTime.now();
        for (UserEntity user : users) {
            Optional<ConversationParticipantEntity> existing =
                    participantRepository.findByConversationIdAndUserId(conversationId, user.getId());
            if (existing.isPresent()) {
                existing.get().setLeftAt(null);
                existing.get().setJoinedAt(now);
                existing.get().setRole(ConversationParticipantEntity.ParticipantRole.MEMBER);
            } else {
                participantRepository.save(participant(conversationId, user.getId(),
                        ConversationParticipantEntity.ParticipantRole.MEMBER, now));
            }
        }
        conversation.setUpdatedAt(now);
        enqueueConversationUpdated(conversationId, activeUserIds(conversationId));
        return get(currentUserId, conversationId);
    }

    @Transactional
    public void removeParticipant(Long currentUserId, Long conversationId, Long targetUserId) {
        requireGroup(conversationId);
        ConversationParticipantEntity target = requireMember(conversationId, targetUserId);
        if (target.getRole() == ConversationParticipantEntity.ParticipantRole.OWNER) {
            throw ApiException.badRequest("OWNER_CANNOT_LEAVE", "The group owner cannot be removed");
        }
        if (!currentUserId.equals(targetUserId)) {
            requireManager(conversationId, currentUserId);
        }
        participantRepository.leave(conversationId, targetUserId, LocalDateTime.now());
        Set<Long> recipients = activeUserIds(conversationId);
        recipients.add(targetUserId);
        enqueueConversationUpdated(conversationId, recipients);
    }

    @Transactional
    public ConversationView changeRole(Long currentUserId, Long conversationId, Long targetUserId,
                                       RoleRequest request) {
        requireGroup(conversationId);
        ConversationParticipantEntity actor = requireMember(conversationId, currentUserId);
        if (actor.getRole() != ConversationParticipantEntity.ParticipantRole.OWNER) {
            throw ApiException.forbidden("Only the owner can change participant roles");
        }
        ConversationParticipantEntity target = requireMember(conversationId, targetUserId);
        if (target.getRole() == ConversationParticipantEntity.ParticipantRole.OWNER
                || request.role() == ConversationParticipantEntity.ParticipantRole.OWNER) {
            throw ApiException.badRequest("INVALID_ROLE", "Ownership transfer is not supported");
        }
        target.setRole(request.role());
        enqueueConversationUpdated(conversationId, activeUserIds(conversationId));
        return get(currentUserId, conversationId);
    }

    public ConversationParticipantEntity requireMember(Long conversationId, Long userId) {
        return participantRepository.findByConversationIdAndUserId(conversationId, userId)
                .filter(participant -> participant.getLeftAt() == null)
                .orElseThrow(() -> ApiException.forbidden("You are not a participant in this conversation"));
    }

    private ConversationEntity requireGroup(Long conversationId) {
        ConversationEntity conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> ApiException.notFound("Conversation not found"));
        if (conversation.getType() != ConversationEntity.ConversationType.GROUP) {
            throw ApiException.badRequest("DIRECT_PARTICIPANTS_IMMUTABLE",
                    "Direct conversation participants cannot be changed");
        }
        return conversation;
    }

    private void requireManager(Long conversationId, Long userId) {
        ConversationParticipantEntity participant = requireMember(conversationId, userId);
        if (participant.getRole() == ConversationParticipantEntity.ParticipantRole.MEMBER) {
            throw ApiException.forbidden("Owner or admin role is required");
        }
    }

    private ConversationView toView(ConversationEntity conversation,
                                    ConversationParticipantEntity currentMembership) {
        List<ConversationParticipantEntity> participants =
                participantRepository.findByConversationIdAndLeftAtIsNull(conversation.getId());
        Map<Long, UserEntity> users = userRepository.findAllById(participants.stream()
                        .map(ConversationParticipantEntity::getUserId).toList()).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));
        List<ConversationView.ParticipantView> participantViews = participants.stream()
                .map(participant -> new ConversationView.ParticipantView(
                        UserView.from(users.get(participant.getUserId())), participant.getRole()))
                .toList();
        MessageView lastMessage = conversation.getLastMessageId() == null ? null
                : messageRepository.findById(conversation.getLastMessageId())
                .map(message -> MessageView.from(message, users.get(message.getSenderId())))
                .orElse(null);
        String title = conversation.getTitle();
        if (conversation.getType() == ConversationEntity.ConversationType.DIRECT) {
            title = participantViews.stream()
                    .map(ConversationView.ParticipantView::user)
                    .filter(user -> !user.id().equals(currentMembership.getUserId()))
                    .map(UserView::displayName)
                    .findFirst().orElse("Direct chat");
        }
        return new ConversationView(
                conversation.getId(), conversation.getType(), title,
                conversation.getCreatedAt(), conversation.getUpdatedAt(), conversation.getLastMessageId(),
                currentMembership.getUnreadCount(), currentMembership.getLastReadMessageId(),
                participantViews, lastMessage
        );
    }

    private ConversationParticipantEntity participant(Long conversationId, Long userId,
                                                       ConversationParticipantEntity.ParticipantRole role,
                                                       LocalDateTime now) {
        return ConversationParticipantEntity.builder()
                .conversationId(conversationId)
                .userId(userId)
                .role(role)
                .joinedAt(now)
                .unreadCount(0)
                .build();
    }

    private Set<Long> activeUserIds(Long conversationId) {
        return participantRepository.findByConversationIdAndLeftAtIsNull(conversationId).stream()
                .map(ConversationParticipantEntity::getUserId)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private void enqueueConversationUpdated(Long conversationId, Set<Long> recipients) {
        RealtimeEvent<tools.jackson.databind.JsonNode> event = RealtimeEvent.create(
                RealtimeEvent.EventType.CONVERSATION_UPDATED,
                objectMapper.valueToTree(Map.of("conversationId", conversationId)));
        outboxService.enqueue("CONVERSATION", conversationId,
                new RedisChatEvent(recipients, "/queue/conversations", event));
    }

    private String directKey(Long first, Long second) {
        return Math.min(first, second) + ":" + Math.max(first, second);
    }

    private String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public record DirectConversationRequest(@NotBlank @Size(max = 100) String username) {}
    public record GroupConversationRequest(
            @NotBlank @Size(max = 255) String title,
            @NotEmpty @Size(max = 100) Set<@NotBlank String> usernames
    ) {}
    public record UsernamesRequest(@NotEmpty @Size(max = 100) Set<@NotBlank String> usernames) {}
    public record RoleRequest(@NotNull ConversationParticipantEntity.ParticipantRole role) {}
}
