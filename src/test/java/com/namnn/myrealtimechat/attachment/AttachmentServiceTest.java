package com.namnn.myrealtimechat.attachment;

import com.namnn.myrealtimechat.TestProperties;
import com.namnn.myrealtimechat.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {
    @Mock
    MessageAttachmentRepository repository;
    @Mock
    AttachmentStorageService storageService;

    AttachmentService service;

    @BeforeEach
    void setUp() {
        service = new AttachmentService(
                repository,
                storageService,
                TestProperties.create(false)
        );
    }

    @Test
    void uploadsImageAndPersistsMetadata() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.png",
                "image/png",
                new byte[]{1, 2, 3}
        );
        when(repository.saveAndFlush(any(MessageAttachmentEntity.class)))
                .thenAnswer(invocation -> {
                    MessageAttachmentEntity attachment = invocation.getArgument(0);
                    attachment.setId(12L);
                    return attachment;
                });
        when(storageService.presignedGet(anyString())).thenReturn("https://files/12");

        AttachmentView result = service.upload(7L, file);

        assertThat(result.type()).isEqualTo(MessageAttachmentEntity.AttachmentType.IMAGE);
        assertThat(result.fileName()).isEqualTo("photo.png");
        verify(storageService).put(anyString(), any(), eq(3L), eq("image/png"));
    }

    @Test
    void rejectsOversizedFileBeforeStorage() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.bin",
                "application/octet-stream",
                new byte[10_485_761]
        );

        assertThatThrownBy(() -> service.upload(7L, file))
                .isInstanceOf(ApiException.class)
                .extracting("code")
                .isEqualTo("ATTACHMENT_TOO_LARGE");
        verifyNoInteractions(storageService);
    }

    @Test
    void claimsOnlyAvailableAttachmentsOwnedBySender() {
        MessageAttachmentEntity attachment = MessageAttachmentEntity.builder()
                .id(12L)
                .uploaderId(7L)
                .status(MessageAttachmentEntity.AttachmentStatus.READY)
                .build();
        when(repository.lockAvailable(argThat(ids -> ids.contains(12L)), eq(7L)))
                .thenReturn(List.of(attachment));

        service.claim(7L, 99L, List.of(12L));

        assertThat(attachment.getMessageId()).isEqualTo(99L);
        assertThat(attachment.getStatus())
                .isEqualTo(MessageAttachmentEntity.AttachmentStatus.ATTACHED);
    }
}
