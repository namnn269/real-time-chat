package com.namnn.myrealtimechat.conversation;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "conversations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversationEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ConversationType type;

    private String title;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "direct_key", unique = true, length = 100)
    private String directKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_message_id")
    private Long lastMessageId;

    public enum ConversationType { DIRECT, GROUP }
}
